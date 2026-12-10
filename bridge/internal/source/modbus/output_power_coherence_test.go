package modbus

import (
	"bytes"
	"context"
	"errors"
	"reflect"
	"strings"
	"testing"

	"github.com/RCooLeR/jinko-exporter/bridge/internal/model"
)

func TestClientFetchOmitsIncoherentOutputPowersAndRecovers(t *testing.T) {
	for _, tt := range []struct {
		name   string
		mutate func([]uint16, []uint16)
	}{
		{"reported negative low with zero high", func(low, high []uint16) { low[6] = 0xFFC7 }},
		{"positive low with negative high", func(low, high []uint16) { high[1] = 0xFFFF }},
		{"phase sum mismatch", func(low, high []uint16) { low[9]++ }},
	} {
		t.Run(tt.name, func(t *testing.T) {
			low, high := liveOutputScalarWords(), liveOutputPowerHighWords()
			tt.mutate(low, high)
			if _, err := decodeOutputActivePowers(low, high); !errors.Is(err, errOutputPowerIncoherent) {
				t.Fatalf("decoder error = %v, want output coherence error", err)
			}
			incoherent := baselineMetadataTestResponses(t)
			incoherent[12] = makeReadResponse(t, outputBlockRead, outputBlockWords(low, high))
			// Fresh values must replace the preceding SOC, even in the poll
			// whose output powers are omitted.
			incoherent[16] = makeReadResponse(t, batteryVoltageSOCRead, []uint16{6017, 59})
			bms := capturedBMSMirrorWords()
			bms[4] = 58
			incoherent[18] = makeReadResponse(t, bmsMirrorsRead, bms)
			responses := append(baselineMetadataTestResponses(t), incoherent[2:]...)
			responses = append(responses, baselineMetadataTestResponses(t)[2:]...)
			dialer := &scriptedDialer{responses: responses}
			client, err := newClient(testModbusConfig(), dialer.DialContext)
			if err != nil {
				t.Fatal(err)
			}
			var snapshots []*model.Snapshot
			for fetch := range 3 {
				snapshot, err := client.Fetch(context.Background())
				if err != nil || snapshot == nil {
					t.Fatalf("Fetch %d snapshot/error = %#v/%v", fetch, snapshot, err)
				}
				snapshots = append(snapshots, snapshot)
				wantWrites := 25
				if fetch == 0 {
					wantWrites = 27
				}
				conn := dialer.connection(fetch)
				if len(conn.writes) != wantWrites || conn.closeCount != 1 || conn.deadlineCalls != 1 {
					t.Fatalf("Fetch %d writes/closes/deadlines = %d/%d/%d, want %d/1/1", fetch, len(conn.writes), conn.closeCount, conn.deadlineCalls, wantWrites)
				}
				if fetch > 0 {
					for index, request := range conn.writes {
						if !bytes.Equal(request, dialer.connection(0).writes[index+2]) {
							t.Fatalf("Fetch %d changed telemetry request %d", fetch, index)
						}
					}
				}
			}
			baseline := outputCoherenceMetricValues(t, snapshots[0])
			want := outputCoherenceMetricValues(t, snapshots[0])
			for _, key := range []string{"INV_O_P_L1", "INV_O_P_L2", "INV_O_P_L3", "INV_O_P_T"} {
				if _, present := want[key]; !present {
					t.Fatalf("baseline lacks output power %s", key)
				}
				delete(want, key)
			}
			want["B_left_cap1"], want["BMS_SOC"] = 59, 58
			got := outputCoherenceMetricValues(t, snapshots[1])
			if !reflect.DeepEqual(got, want) {
				t.Fatalf("incoherent poll metrics = %#v, want only output powers omitted and fresh SOC = %#v", got, want)
			}
			if got := outputCoherenceMetricValues(t, snapshots[2]); !reflect.DeepEqual(got, baseline) {
				t.Fatal("coherent next poll did not restore all four output powers")
			}
			if snapshots[1].Source != "modbus" || snapshots[1].CollectedAt.Before(snapshots[0].CollectedAt) {
				t.Fatal("incoherent output powers lost local source or fresh collection time")
			}
			if dialer.attemptCount() != 3 || dialer.connectionCount() != 3 || dialer.responseCount() != 77 {
				t.Fatal("output power omission added a retry, reconnect, or changed the fixed read plan")
			}
		})
	}
}

func TestOutputPowerIncoherenceDoesNotMaskFatalDecoderErrors(t *testing.T) {
	for _, tt := range []struct {
		name   string
		mutate func([]uint16, []uint16) ([]uint16, []uint16)
	}{
		{"short low block", func(low, high []uint16) ([]uint16, []uint16) { return low[:11], high }},
		{"short high block", func(low, high []uint16) ([]uint16, []uint16) { return low, high[:4] }},
		{"unknown L1 high", func(low, high []uint16) ([]uint16, []uint16) { high[0] = 1; return low, high }},
		{"unknown L2 high after incoherent L1", func(low, high []uint16) ([]uint16, []uint16) { high[1] = 1; return low, high }},
		{"unknown L3 high after incoherent L1", func(low, high []uint16) ([]uint16, []uint16) { high[2] = 1; return low, high }},
		{"unknown total high after incoherent L1", func(low, high []uint16) ([]uint16, []uint16) { high[3] = 1; return low, high }},
	} {
		t.Run(tt.name, func(t *testing.T) {
			low, high := liveOutputScalarWords(), liveOutputPowerHighWords()
			low[6] = 0xFFC7
			low, high = tt.mutate(low, high)
			_, err := decodeOutputActivePowers(low, high)
			if err == nil || errors.Is(err, errOutputPowerIncoherent) {
				t.Fatalf("decoder error = %v, want fatal error rather than omittable incoherence", err)
			}
		})
	}
}

func TestClientFetchOutputPowerIncoherenceDoesNotMaskFatalResponses(t *testing.T) {
	for _, tt := range []struct {
		name      string
		mutate    func(*testing.T, [][]byte)
		wantError string
		wantReads int
	}{
		{
			name: "unsupported later output high word",
			mutate: func(t *testing.T, responses [][]byte) {
				high := liveOutputPowerHighWords()
				high[3] = 1
				low := liveOutputScalarWords()
				low[6] = 0xFFC7
				responses[12] = makeReadResponse(t, outputBlockRead, outputBlockWords(low, high))
			},
			wantError: "high word register 694", wantReads: 13,
		},
		{
			name: "short output block",
			mutate: func(t *testing.T, responses [][]byte) {
				responses[12] = makeReadResponseForFuzz(outputBlockRead, outputBlockWords(liveOutputScalarWords(), liveOutputPowerHighWords())[:68])
			},
			wantError: "read output scalars and powers", wantReads: 13,
		},
		{
			name: "invalid output voltage",
			mutate: func(t *testing.T, responses [][]byte) {
				low := liveOutputScalarWords()
				low[0], low[6] = 6000, 0xFFC7
				responses[12] = makeReadResponse(t, outputBlockRead, outputBlockWords(low, liveOutputPowerHighWords()))
			},
			wantError: "decode output scalars", wantReads: 13,
		},
		{
			name: "later invalid battery SOC",
			mutate: func(t *testing.T, responses [][]byte) {
				responses[16] = makeReadResponse(t, batteryVoltageSOCRead, []uint16{6017, 101})
			},
			wantError: "SOC", wantReads: 17,
		},
		{
			name: "later invalid BMS SOC",
			mutate: func(t *testing.T, responses [][]byte) {
				bms := capturedBMSMirrorWords()
				bms[4] = 101
				responses[18] = makeReadResponse(t, bmsMirrorsRead, bms)
			},
			wantError: "BMS", wantReads: 19,
		},
		{
			name: "last response checksum",
			mutate: func(t *testing.T, responses [][]byte) {
				last := responses[len(responses)-1]
				last[len(last)-2] ^= 1
			},
			wantError: "checksum", wantReads: 27,
		},
	} {
		t.Run(tt.name, func(t *testing.T) {
			responses := baselineMetadataTestResponses(t)
			low := liveOutputScalarWords()
			low[6] = 0xFFC7
			responses[12] = makeReadResponse(t, outputBlockRead, outputBlockWords(low, liveOutputPowerHighWords()))
			tt.mutate(t, responses)
			dialer := &scriptedDialer{responses: responses}
			client, err := newClient(testModbusConfig(), dialer.DialContext)
			if err != nil {
				t.Fatal(err)
			}
			snapshot, err := client.Fetch(context.Background())
			if err == nil || !strings.Contains(err.Error(), tt.wantError) || snapshot != nil {
				t.Fatalf("Fetch snapshot/error = %#v/%v, want nil and %q", snapshot, err, tt.wantError)
			}
			conn := dialer.connection(0)
			if dialer.attemptCount() != 1 || dialer.connectionCount() != 1 || len(conn.writes) != tt.wantReads || dialer.responseCount() != tt.wantReads || conn.closeCount != 1 {
				t.Fatal("fatal response failed to stop the fixed plan without retry or reconnect")
			}
		})
	}
}

func outputCoherenceMetricValues(t *testing.T, snapshot *model.Snapshot) map[string]float64 {
	t.Helper()
	values := make(map[string]float64, len(snapshot.Metrics))
	for _, metric := range snapshot.Metrics {
		if _, duplicate := values[metric.Key]; duplicate {
			t.Fatalf("duplicate metric %s", metric.Key)
		}
		values[metric.Key] = metric.Value
	}
	return values
}

func TestClientOutputBlockCrossesZeroWithoutMixedResponses(t *testing.T) {
	negative := baselineMetadataTestResponses(t)
	positive := baselineMetadataTestResponses(t)
	negativeWords := outputBlockWords(nightOutputScalarWords(), nightOutputPowerHighWords())
	positiveWords := outputBlockWords(liveOutputScalarWords(), liveOutputPowerHighWords())
	for i := 12; i < 64; i++ {
		negativeWords[i] = 0xFFFF
		positiveWords[i] = uint16(i * 997)
	}
	negative[12] = makeReadResponse(t, outputBlockRead, negativeWords)
	positive[12] = makeReadResponse(t, outputBlockRead, positiveWords)
	dialer := &scriptedDialer{responses: append(negative, positive[2:]...)}
	client, err := newClient(testModbusConfig(), dialer.DialContext)
	if err != nil {
		t.Fatal(err)
	}
	for poll, want := range [][4]float64{{-10, -20, 117, 87}, {879, 883, 1092, 2854}} {
		snapshot, err := client.Fetch(context.Background())
		if err != nil {
			t.Fatalf("poll %d: %v", poll, err)
		}
		values := outputCoherenceMetricValues(t, snapshot)
		for phase, key := range []string{"INV_O_P_L1", "INV_O_P_L2", "INV_O_P_L3", "INV_O_P_T"} {
			value, present := values[key]
			if !present || value != want[phase] {
				t.Fatalf("poll %d %s = %v/%t, want %v", poll, key, value, present, want[phase])
			}
		}
	}
	if dialer.responseCount() != 52 || len(dialer.connection(0).writes) != 27 || len(dialer.connection(1).writes) != 25 {
		t.Fatal("zero crossing changed fixed read budgets")
	}
}
