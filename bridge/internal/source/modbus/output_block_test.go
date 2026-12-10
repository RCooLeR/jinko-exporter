package modbus

import (
	"bytes"
	"encoding/hex"
	"reflect"
	"slices"
	"testing"
)

func TestOutputBlockCapturedNegativePower(t *testing.T) {
	// Payload from the one-shot 627x69 target read on 2026-12-04T16:18:10Z.
	// Only the existing output scalar/active-power fields are interpreted.
	words := []uint16{
		2328, 2307, 2350, 65526, 65516, 60, 65478, 65459, 111, 65512, 270, 5004,
		88, 0, 0, 300, 317, 2354, 2327, 2363, 0, 0, 0, 24, 0, 301, 331, 331,
		5004, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
		0, 0, 0, 0, 0, 0, 0, 0, 5, 0, 0, 0, 0, 0, 0, 0, 65535, 65535, 0, 65535, 0,
	}
	frame := makeReadResponse(t, outputBlockRead, words)
	parsed, err := parseReadResponse(frame, testLoggerSerial, modbusUnitID, outputBlockRead)
	if err != nil || !reflect.DeepEqual(parsed, words) {
		t.Fatalf("captured payload round trip = %v/%v", parsed, err)
	}
	scalars, err := decodeOutputScalars(parsed[:12])
	if err != nil || scalars.voltages != [3]float64{232.8, 230.7, 235} ||
		scalars.currents != [3]float64{-0.1, -0.2, 0.6} || scalars.frequencyHz != 50.04 {
		t.Fatalf("captured output scalars = %#v/%v", scalars, err)
	}
	powers, err := decodeOutputActivePowers(parsed[:12], parsed[64:])
	if err != nil || powers != [4]float64{-58, -77, 111, -24} {
		t.Fatalf("captured output powers = %v/%v", powers, err)
	}
}

// Synthetic full-size wire oracle; no payload is claimed as a live sample.
const outputBlockWireHex = "a59d001015244b78563412020100000000000000000000000001038a0000000100020003000400050006000700080009000a000b000c000d000e000f0010001100120013001400150016001700180019001a001b001c001d001e001f0020002100220023002400250026002700280029002a002b002c002d002e002f0030003100320033003400350036003700380039003a003b003c003d003e003f004000410042004300449e7a1815"

func outputBlockWireFrame(t *testing.T) []byte {
	t.Helper()
	frame, err := hex.DecodeString(outputBlockWireHex)
	if err != nil {
		t.Fatal(err)
	}
	return frame
}

func TestOutputBlockFullSizeWireResponse(t *testing.T) {
	frame := outputBlockWireFrame(t)
	if len(frame) != 170 {
		t.Fatalf("frame length = %d, want 170", len(frame))
	}
	values, err := parseReadResponse(frame, testLoggerSerial, modbusUnitID, outputBlockRead)
	if err != nil {
		t.Fatal(err)
	}
	if len(values) != 69 {
		t.Fatalf("words = %d, want 69", len(values))
	}
	for i, value := range values {
		if value != uint16(i) {
			t.Fatalf("word %d = %d", i, value)
		}
	}
}

func TestOutputBlockRejectsInvalidAndRetiredReplies(t *testing.T) {
	tests := []struct {
		name   string
		mutate func([]byte)
	}{
		{"CRC", func(f []byte) { f[166] ^= 1; refreshOuterChecksum(f) }},
		{"length", func(f []byte) { f[1]--; refreshOuterChecksum(f) }},
		{"identity", func(f []byte) { f[7] ^= 1; refreshOuterChecksum(f) }},
		{"sequence", func(f []byte) { f[5] = 0x0e; refreshOuterChecksum(f) }},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			frame := outputBlockWireFrame(t)
			tt.mutate(frame)
			if values, err := parseReadResponse(frame, testLoggerSerial, modbusUnitID, outputBlockRead); err == nil || len(values) != 0 {
				t.Fatalf("invalid reply returned %v/%v", values, err)
			}
		})
	}
	// Historical separate low/high replies are deliberately rejected, never joined.
	for _, old := range []string{
		"a52b0010150e5778563412020100000000000000000000000001031809550969093a017c017c01cc036f037304440b260b261383844bb915",
		"a51d0010150f4b78563412020100000000000000000000000001030affffffff00000000ffff150ada15",
	} {
		frame, err := hex.DecodeString(old)
		if err != nil {
			t.Fatal(err)
		}
		if _, err := parseReadResponse(frame, testLoggerSerial, modbusUnitID, outputBlockRead); err == nil {
			t.Fatal("accepted retired separate output reply")
		}
	}
}

func TestOutputBlockFragmentedFrameWithHeartbeat(t *testing.T) {
	frame := outputBlockWireFrame(t)
	stream := bytes.Join([][]byte{makeHeartbeatTestFrame(), frame}, nil)
	conn := &memoryConn{reader: &oneByteReader{reader: bytes.NewReader(stream)}}
	session := openHeartbeatTestSession(t, conn)
	// Establish the prior approved plan position without adding unrelated wire data.
	plan := fetchReadPlan(true, false)
	for i, id := range plan {
		if id == outputBlockRead {
			session.next = i
			break
		}
	}
	values, err := session.readApproved(outputBlockRead)
	if err != nil {
		t.Fatal(err)
	}
	want := make([]uint16, 69)
	for i := range want {
		want[i] = uint16(i)
	}
	if !slices.Equal(values, want) {
		t.Fatalf("values = %v", values)
	}
	assertHeartbeatTestWrites(t, conn, outputBlockRead)
}

func TestOutputBlockRejectsRetiredSeparateRequests(t *testing.T) {
	for _, old := range []string{
		"a5170010450e007856341202000000000000000000000000000001030273000cb5ac7615",
		"a5170010450f0078563412020000000000000000000000000000010302b3000575965a15",
	} {
		frame, err := hex.DecodeString(old)
		if err != nil {
			t.Fatal(err)
		}
		if err := validateReadRequest(frame, testLoggerSerial, modbusUnitID, outputBlockRead); err == nil {
			t.Fatal("accepted retired separate output request")
		}
	}
}

func TestOutputBlockFrameBoundRejectsOneByteOverMaximum(t *testing.T) {
	if maxV5FrameLength != 170 {
		t.Fatalf("frame bound = %d, want 170", maxV5FrameLength)
	}
	// A 158-byte advertised payload implies a 171-byte complete frame.
	reader := bytes.NewReader([]byte{0xA5, 0x9E, 0x00})
	if _, err := readOneV5Frame(reader); err == nil {
		t.Fatal("accepted advertised frame one byte over approved maximum")
	}
}
