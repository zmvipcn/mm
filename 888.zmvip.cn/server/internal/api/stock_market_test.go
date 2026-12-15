package api

import "testing"

func TestNormalizeStockCode(t *testing.T) {
	cases := map[string][2]string{
		"600519":   {"SH", "600519"},
		"SH600519": {"SH", "600519"},
		"sz000001": {"SZ", "000001"},
		"000001":   {"SZ", "000001"},
		"300750":   {"SZ", "300750"},
		"920001":   {"BJ", "920001"},
	}
	for input, want := range cases {
		market, digits := normalizeStockCode(input)
		if market != want[0] || digits != want[1] {
			t.Fatalf("%s: got %s/%s want %s/%s", input, market, digits, want[0], want[1])
		}
	}
}
