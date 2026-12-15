package api

import (
	"strings"
	"testing"
)

func TestParseTencentIndexLine(t *testing.T) {
	fields := make([]string, 33)
	fields[0] = "1"
	fields[1] = "上证指数"
	fields[2] = "000001"
	fields[3] = "3633.33"
	fields[4] = "3632.59"
	fields[32] = "0.02"
	line := `v_sh000001="` + strings.Join(fields, "~") + `";`

	q, ok := parseTencentIndexLine(line)
	if !ok {
		t.Fatal("expected line to parse")
	}
	if q.Current != 3633.33 || q.PrevClose != 3632.59 || q.Change != 0.02 {
		t.Fatalf("unexpected quote: %+v", q)
	}
}

func TestParseTencentIndexLineInvalid(t *testing.T) {
	if _, ok := parseTencentIndexLine(`v_sh000001="1~short"`); ok {
		t.Fatal("expected short line to be rejected")
	}
	if _, ok := parseTencentIndexLine("not a quote"); ok {
		t.Fatal("expected junk to be rejected")
	}
}
