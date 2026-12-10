package modbus

import "fmt"

type energyDivisor uint16

const (
	energyWholeKWh  energyDivisor = 1
	energyTenthsKWh energyDivisor = 10
)

// energyDivisorForFirmware admits only the two observed target firmware tuples.
// Protocol 0105 alone is not evidence that every model uses the new units.
// Missing metadata must not silently apply the old divisor after an upgrade.
func energyDivisorForFirmware(metadata map[string]string) (energyDivisor, error) {
	protocol := metadata["protocol_version_hex"]
	control := metadata["control_firmware_words"]
	communication := metadata["communication_firmware_words"]
	switch {
	case protocol == "0104" && control == "3001-1087" && communication == "0000-2002-2017":
		return energyTenthsKWh, nil
	case protocol == "0105" && control == "3001-1133" && communication == "0000-2001-C048":
		return energyWholeKWh, nil
	default:
		return 0, fmt.Errorf("unvalidated energy units for protocol %q, control firmware %q, communication firmware %q; firmware metadata must be enabled and recognized", protocol, control, communication)
	}
}
