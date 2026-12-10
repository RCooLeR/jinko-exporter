package modbus

import (
	"bytes"
	"context"
	"encoding/binary"
	"errors"
	"io"
	"net"
	"net/netip"
	"slices"
	"strings"
	"sync/atomic"
	"testing"
	"testing/synctest"
	"time"
)

// This is the one-byte-payload heartbeat envelope seen in upstream Solarman
// captures, with a synthetic logger identity and an unrelated sequence number.
func makeHeartbeatTestFrame() []byte {
	frame := []byte{0xA5, 0x01, 0x00, 0x10, 0x47, 0xFE, 0xA7, 0x78, 0x56, 0x34, 0x12, 0x00, 0x00, 0x15}
	frame[len(frame)-2] = checksum8(frame[1 : len(frame)-2])
	return frame
}

func openHeartbeatTestSession(t *testing.T, conn net.Conn) *readSession {
	t.Helper()
	ctx, cancel := context.WithTimeout(t.Context(), time.Second)
	t.Cleanup(cancel)
	dialCalls := 0
	session, err := openReadSession(ctx, func(context.Context, string, string) (net.Conn, error) {
		dialCalls++
		if dialCalls != 1 {
			t.Error("heartbeat handling attempted to reconnect")
		}
		return conn, nil
	}, netip.MustParseAddr("192.168.50.25"), 8899, testLoggerSerial, modbusUnitID, true, false)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = session.Close() })
	return session
}

func assertHeartbeatTestWrites(t *testing.T, conn *memoryConn, ids ...readID) {
	t.Helper()
	if len(conn.writes) != len(ids) {
		t.Fatalf("application writes = %d, want exactly %d approved FC03 requests", len(conn.writes), len(ids))
	}
	for i, id := range ids {
		want, err := buildReadRequest(testLoggerSerial, modbusUnitID, id)
		if err != nil {
			t.Fatal(err)
		}
		if !bytes.Equal(conn.writes[i], want) {
			t.Fatalf("write %d is not the original approved FC03 request", i)
		}
	}
	if conn.deadlineCalls != 1 {
		t.Fatalf("deadline was set %d times, want one absolute session deadline", conn.deadlineCalls)
	}
}

func TestReadSessionHeartbeatPreservesRepliesAndRequestOrder(t *testing.T) {
	for _, fragmented := range []bool{false, true} {
		name := "coalesced"
		if fragmented {
			name = "one_byte_reads"
		}
		t.Run(name, func(t *testing.T) {
			ids := []readID{deviceTypeRead, capabilityRead, generatorPortModeRead}
			wantValues := [][]uint16{{expectedDeviceType}, {12000, 2, 0x0203}, {0}}
			stream := bytes.Join([][]byte{
				makeHeartbeatTestFrame(),
				makeReadResponse(t, ids[0], wantValues[0]),
				// A heartbeat after a reply must be consumed by the next read,
				// without consuming or publishing any of that read's response.
				makeHeartbeatTestFrame(),
				makeReadResponse(t, ids[1], wantValues[1]),
				makeReadResponse(t, ids[2], wantValues[2]),
			}, nil)
			var reader io.Reader = bytes.NewReader(stream)
			if fragmented {
				reader = &oneByteReader{reader: reader}
			}
			conn := &memoryConn{reader: reader}
			session := openHeartbeatTestSession(t, conn)
			for i, id := range ids {
				got, err := session.readApproved(id)
				if err != nil {
					t.Fatalf("read %d with heartbeat: %v", id, err)
				}
				if !slices.Equal(got, wantValues[i]) {
					t.Fatalf("read %d values = %v, want %v", id, got, wantValues[i])
				}
			}
			assertHeartbeatTestWrites(t, conn, ids...)
			if conn.closed {
				t.Fatal("valid heartbeat closed the session")
			}
		})
	}
}

func TestReadSessionHeartbeatBudgetAllowsFourAndStillReadsNextReply(t *testing.T) {
	heartbeats := bytes.Repeat(makeHeartbeatTestFrame(), 4)
	stream := bytes.Join([][]byte{
		heartbeats,
		makeReadResponse(t, deviceTypeRead, []uint16{expectedDeviceType}),
		makeReadResponse(t, capabilityRead, []uint16{12000, 2, 0x0203}),
	}, nil)
	conn := &memoryConn{reader: bytes.NewReader(stream)}
	session := openHeartbeatTestSession(t, conn)
	for _, id := range []readID{deviceTypeRead, capabilityRead} {
		if _, err := session.readApproved(id); err != nil {
			t.Fatalf("read %d after four heartbeats: %v", id, err)
		}
	}
	assertHeartbeatTestWrites(t, conn, deviceTypeRead, capabilityRead)
}

func TestReadSessionHeartbeatBudgetIsSharedAcrossEntireFetch(t *testing.T) {
	stream := bytes.Join([][]byte{
		bytes.Repeat(makeHeartbeatTestFrame(), 3),
		makeReadResponse(t, deviceTypeRead, []uint16{expectedDeviceType}),
		makeHeartbeatTestFrame(),
		makeReadResponse(t, capabilityRead, []uint16{12000, 2, 0x0203}),
		makeHeartbeatTestFrame(),
		makeReadResponse(t, generatorPortModeRead, []uint16{0}),
	}, nil)
	conn := &memoryConn{reader: bytes.NewReader(stream)}
	session := openHeartbeatTestSession(t, conn)
	for _, id := range []readID{deviceTypeRead, capabilityRead} {
		if _, err := session.readApproved(id); err != nil {
			t.Fatalf("read within heartbeat budget: %v", err)
		}
	}
	if values, err := session.readApproved(generatorPortModeRead); err == nil || len(values) != 0 {
		t.Fatalf("fifth heartbeat returned values/error = %v/%v, want failure", values, err)
	}
	if _, err := session.readApproved(generatorEnergyRead); err == nil || !strings.Contains(err.Error(), "poisoned") {
		t.Fatalf("read after heartbeat limit error = %v, want poisoned session", err)
	}
	assertHeartbeatTestWrites(t, conn, deviceTypeRead, capabilityRead, generatorPortModeRead)
	if conn.closeCount != 1 {
		t.Fatalf("close count = %d, want one", conn.closeCount)
	}
}

func TestReadSessionHeartbeatRejectsMalformedOrUnknownEnvelope(t *testing.T) {
	tests := []struct {
		name   string
		mutate func([]byte) []byte
	}{
		{name: "checksum", mutate: func(f []byte) []byte { f[12] ^= 1; return f }},
		{name: "start_marker", mutate: func(f []byte) []byte { f[0] = 0xA4; return f }},
		{name: "end_marker", mutate: func(f []byte) []byte { f[13] = 0x16; return f }},
		{name: "different_logger", mutate: func(f []byte) []byte { f[7] ^= 1; return heartbeatTestChecksum(f) }},
		{name: "unknown_payload", mutate: func(f []byte) []byte { f[11] = 1; return heartbeatTestChecksum(f) }},
		{name: "unknown_control", mutate: func(f []byte) []byte { f[4] = 0x48; return heartbeatTestChecksum(f) }},
		{name: "wrong_control_suffix", mutate: func(f []byte) []byte { f[3] = 0x11; return heartbeatTestChecksum(f) }},
		{name: "short_modbus_response", mutate: func(f []byte) []byte { f[4] = 0x15; return heartbeatTestChecksum(f) }},
		{name: "empty_payload", mutate: func(f []byte) []byte { f[1] = 0; return heartbeatTestChecksum(f) }},
		{name: "extra_payload", mutate: func(f []byte) []byte {
			f = append(f[:12], 0, 0, 0x15)
			f[1] = 2
			return heartbeatTestChecksum(f)
		}},
		{name: "oversized_envelope", mutate: func(f []byte) []byte {
			binary.LittleEndian.PutUint16(f[1:3], 0x7FFF)
			return heartbeatTestChecksum(f)
		}},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			bad := tt.mutate(makeHeartbeatTestFrame())
			stream := append(bad, makeReadResponse(t, deviceTypeRead, []uint16{expectedDeviceType})...)
			conn := &memoryConn{reader: bytes.NewReader(stream)}
			session := openHeartbeatTestSession(t, conn)
			if values, err := session.readApproved(deviceTypeRead); err == nil || len(values) != 0 {
				t.Fatalf("malformed frame followed by valid reply returned %v/%v, want failure", values, err)
			}
			if _, err := session.readApproved(capabilityRead); err == nil || !strings.Contains(err.Error(), "poisoned") {
				t.Fatalf("read after malformed frame error = %v, want poisoned session", err)
			}
			assertHeartbeatTestWrites(t, conn, deviceTypeRead)
			if conn.closeCount != 1 {
				t.Fatalf("close count = %d, want one", conn.closeCount)
			}
		})
	}
}

func heartbeatTestChecksum(frame []byte) []byte {
	frame[len(frame)-2] = checksum8(frame[1 : len(frame)-2])
	return frame
}

func TestReadSessionHeartbeatDoesNotRelaxModbusResponseValidation(t *testing.T) {
	tests := []struct {
		name   string
		mutate func([]byte)
		want   string
	}{
		{name: "stale_sequence", mutate: func(f []byte) { f[5] ^= 0x80 }, want: "sequence"},
		{name: "different_logger", mutate: func(f []byte) { f[7] ^= 1 }, want: "serial"},
		{name: "modbus_crc", mutate: func(f []byte) { f[len(f)-4] ^= 1 }, want: "CRC"},
		{name: "response_control", mutate: func(f []byte) { f[4] = 0x17 }, want: "control"},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			response := makeReadResponse(t, deviceTypeRead, []uint16{expectedDeviceType})
			tt.mutate(response)
			heartbeatTestChecksum(response)
			stream := bytes.Join([][]byte{
				makeHeartbeatTestFrame(), response,
				makeReadResponse(t, deviceTypeRead, []uint16{expectedDeviceType}),
			}, nil)
			conn := &memoryConn{reader: bytes.NewReader(stream)}
			session := openHeartbeatTestSession(t, conn)
			if values, err := session.readApproved(deviceTypeRead); err == nil || !strings.Contains(err.Error(), tt.want) || len(values) != 0 {
				t.Fatalf("invalid response after heartbeat returned %v/%v, want %q rejection", values, err, tt.want)
			}
			assertHeartbeatTestWrites(t, conn, deviceTypeRead)
			if conn.closeCount != 1 {
				t.Fatalf("close count = %d, want one", conn.closeCount)
			}
		})
	}
}

func TestReadSessionHeartbeatAloneCannotSupplyMeasurements(t *testing.T) {
	conn := &memoryConn{reader: bytes.NewReader(makeHeartbeatTestFrame())}
	session := openHeartbeatTestSession(t, conn)
	if values, err := session.readApproved(deviceTypeRead); !errors.Is(err, io.EOF) || len(values) != 0 {
		t.Fatalf("heartbeat without reply returned %v/%v, want EOF", values, err)
	}
	assertHeartbeatTestWrites(t, conn, deviceTypeRead)
	if conn.closeCount != 1 {
		t.Fatalf("close count = %d, want one", conn.closeCount)
	}
}

func TestReadSessionHeartbeatDoesNotExtendAbsoluteDeadline(t *testing.T) {
	synctest.Test(t, func(t *testing.T) {
		client, server := net.Pipe()
		t.Cleanup(func() { _ = server.Close() })
		conn := &heartbeatDeadlineTestConn{Conn: client}
		session := openHeartbeatTestSession(t, conn)
		serverDone := make(chan error, 1)
		go func() {
			request := make([]byte, v5RequestLength)
			if _, err := io.ReadFull(server, request); err != nil {
				serverDone <- err
				return
			}
			if _, err := server.Write(makeHeartbeatTestFrame()); err != nil {
				serverDone <- err
				return
			}
			// No Modbus reply follows. Any unexpected ACK/retry is counted
			// separately while the read must end at the original deadline.
			_, err := io.Copy(io.Discard, server)
			serverDone <- err
		}()
		started := time.Now()
		values, err := session.readApproved(deviceTypeRead)
		if err == nil || len(values) != 0 {
			t.Fatalf("heartbeat without Modbus reply returned %v/%v, want deadline failure", values, err)
		}
		synctest.Wait()
		if !errors.Is(session.ctx.Err(), context.DeadlineExceeded) {
			t.Fatalf("session context = %v, want deadline exceeded", session.ctx.Err())
		}
		if elapsed := time.Since(started); elapsed != time.Second {
			t.Fatalf("read took %s of virtual time, want original one-second deadline", elapsed)
		}
		if conn.writes.Load() != 1 || conn.deadlines.Load() != 1 {
			t.Fatalf("writes/deadlines = %d/%d, want 1/1", conn.writes.Load(), conn.deadlines.Load())
		}
		if err := <-serverDone; err != nil {
			t.Fatalf("mock logger: %v", err)
		}
	})
}

type heartbeatDeadlineTestConn struct {
	net.Conn
	writes    atomic.Int32
	deadlines atomic.Int32
}

func (conn *heartbeatDeadlineTestConn) Write(data []byte) (int, error) {
	conn.writes.Add(1)
	return conn.Conn.Write(data)
}

func (conn *heartbeatDeadlineTestConn) SetDeadline(deadline time.Time) error {
	conn.deadlines.Add(1)
	return conn.Conn.SetDeadline(deadline)
}

func FuzzV5HeartbeatNeverBecomesTelemetry(f *testing.F) {
	f.Add(makeHeartbeatTestFrame())
	f.Add([]byte{0xA5, 0x01, 0x00})
	f.Add([]byte{})
	f.Add(makeReadResponseForFuzz(deviceTypeRead, []uint16{expectedDeviceType}))
	f.Fuzz(func(t *testing.T, frame []byte) {
		heartbeat, err := isV5Heartbeat(frame, testLoggerSerial)
		if !heartbeat {
			return
		}
		if err != nil {
			t.Fatalf("accepted heartbeat also returned an error: %v", err)
		}
		if values, err := parseReadResponse(frame, testLoggerSerial, modbusUnitID, deviceTypeRead); err == nil || len(values) != 0 {
			t.Fatalf("heartbeat became inverter telemetry: %v/%v", values, err)
		}
		next := makeReadResponseForFuzz(deviceTypeRead, []uint16{expectedDeviceType})
		stream := bytes.NewReader(append(bytes.Clone(frame), next...))
		if got, err := readOneV5Frame(stream); err != nil || !bytes.Equal(got, frame) {
			t.Fatalf("accepted heartbeat lost its frame boundary: %x/%v", got, err)
		}
		if got, err := readOneV5Frame(stream); err != nil || !bytes.Equal(got, next) {
			t.Fatalf("heartbeat corrupted the following response: %x/%v", got, err)
		}
	})
}
