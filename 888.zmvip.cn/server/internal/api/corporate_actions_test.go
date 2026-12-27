package api

import "testing"

func TestDividendTaxRate(t *testing.T) {
	cases := []struct {
		record string
		start  string
		want   float64
	}{
		{"2026-12-25", "2026-12-01", 0.20},
		{"2026-12-25", "2026-06-01", 0.10},
		{"2026-12-25", "2024-01-01", 0},
		{"2026-12-25", "", 0.10},
		{"", "2024-01-01", 0.10},
	}
	for _, c := range cases {
		if got := dividendTaxRate(c.record, c.start); got != c.want {
			t.Fatalf("dividendTaxRate(%q,%q) = %v, want %v", c.record, c.start, got, c.want)
		}
	}
}

func TestCalcTPlanBonus(t *testing.T) {
	p := &tTradingPlan{CurrentPrice: 11}
	trades := []tTradingTrade{
		{Side: "buy", Price: 10, Qty: 100, Fee: 0, TradeDate: "2026-01-01"},
		{Side: "bonus", Price: 0, Qty: 30, Fee: 0, TradeDate: "2026-06-01"},
	}
	calcTPlan(p, trades)
	if p.PositionQty != 130 {
		t.Fatalf("position = %v, want 130", p.PositionQty)
	}
	if p.AvgCost != round4(1000.0/130.0) {
		t.Fatalf("avg cost = %v, want %v", p.AvgCost, round4(1000.0/130.0))
	}
	if p.LastTradeSide != "buy" || p.LastTradeQty != 100 {
		t.Fatalf("last trade = %s %d, want buy 100", p.LastTradeSide, p.LastTradeQty)
	}
}
