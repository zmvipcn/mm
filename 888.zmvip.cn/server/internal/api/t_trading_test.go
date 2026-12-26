package api

import "testing"

func TestCalcTTradeFeeDefaultAndCustom(t *testing.T) {
	p := &tTradingPlan{
		FeeRate:         0.025,
		MinFee:          5,
		StampDutyRate:   0.05,
		TransferFeeRate: 0.001,
	}
	total, commission, stamp, transfer := calcTTradeFee(p, "buy", 10, 100)
	if commission != 5 || transfer != 0.01 || stamp != 0 || total != 5.01 {
		t.Fatalf("buy default fee = %v (%v/%v/%v), want 5.01 (5/0.01/0)", total, commission, transfer, stamp)
	}
	total, commission, stamp, transfer = calcTTradeFee(p, "dividend", 100, 100)
	if total != 0 || commission != 0 || stamp != 0 || transfer != 0 {
		t.Fatalf("dividend fee = %v (%v/%v/%v), want 0", total, commission, transfer, stamp)
	}
	total, commission, stamp, transfer = calcTTradeFee(p, "sell", 100, 100)
	if commission != 5 || transfer != 0.1 || stamp != 5 || total != 10.1 {
		t.Fatalf("sell default fee = %v (%v/%v/%v), want 10.1 (5/0.1/5)", total, commission, transfer, stamp)
	}
	custom := &tTradingPlan{FeeRate: 0.01, MinFee: 0, StampDutyRate: 0.02, TransferFeeRate: 0.002}
	total, commission, stamp, transfer = calcTTradeFee(custom, "sell", 100, 100)
	if commission != 1 || transfer != 0.2 || stamp != 2 || total != 3.2 {
		t.Fatalf("sell custom fee = %v (%v/%v/%v), want 3.2 (1/0.2/2)", total, commission, transfer, stamp)
	}
}

func TestCalcTPlanDividend(t *testing.T) {
	p := &tTradingPlan{CurrentPrice: 12}
	trades := []tTradingTrade{
		{Side: "buy", Price: 10, Qty: 100, Fee: 5},
		{Side: "sell", Price: 12, Qty: 100, Fee: 5},
		{Side: "dividend", Price: 0.5, Qty: 100, Fee: 0, TradeDate: "2026-12-03"},
	}
	calcTPlan(p, trades)
	if trades[2].RealizedProfit != 50 {
		t.Fatalf("dividend realized = %v, want 50", trades[2].RealizedProfit)
	}
	if p.RealizedProfit != 240 {
		t.Fatalf("plan realized = %v, want 240", p.RealizedProfit)
	}
	if p.PositionQty != 0 {
		t.Fatalf("position = %v, want 0", p.PositionQty)
	}
	if p.LastTradeSide != "sell" || p.LastTradePrice != 12 {
		t.Fatalf("last trade = %s %v, want sell 12", p.LastTradeSide, p.LastTradePrice)
	}
	if p.LastTradeQty != 100 {
		t.Fatalf("last trade qty = %v, want 100", p.LastTradeQty)
	}
}

func TestCalcTPlanDilutedCost(t *testing.T) {
	p := &tTradingPlan{CurrentPrice: 11}
	trades := []tTradingTrade{
		{Side: "buy", Price: 10, Qty: 200, Fee: 0},
		{Side: "sell", Price: 12, Qty: 100, Fee: 0},
		{Side: "dividend", Price: 0.2, Qty: 100, Fee: 0},
	}
	calcTPlan(p, trades)
	// 摊薄成本 = (买入2000 - 卖出1200 - 股息20) / 剩余100 = 7.8
	if p.AvgCost != 7.8 {
		t.Fatalf("diluted avg cost = %v, want 7.8", p.AvgCost)
	}
	if p.PositionQty != 100 {
		t.Fatalf("position = %v, want 100", p.PositionQty)
	}
	if p.RealizedProfit != 220 {
		t.Fatalf("realized = %v, want 220", p.RealizedProfit)
	}
	// 浮动仍按真实买入均价 10：(11-10)*100 = 100
	if p.Unrealized != 100 {
		t.Fatalf("unrealized = %v, want 100", p.Unrealized)
	}
	if p.TotalProfit != 320 {
		t.Fatalf("total = %v, want 320", p.TotalProfit)
	}
}

func TestCalcTSuggestGridUsesLastTradePrice(t *testing.T) {
	p := tTradingPlan{
		SuggestMode:    "grid",
		BasePrice:      10,
		Ratio:          10,
		CurrentPrice:   20,
		LastTradeSide:  "buy",
		LastTradePrice: 10.0 / 1.1,
	}
	buy, sell, nextSide, nextPrice := calcTSuggest(p)
	if nextSide != "sell" || nextPrice != 10 || sell != 10 || buy != 8.26 {
		t.Fatalf("grid after buy = buy %v sell %v next %s %v, want buy 8.26 sell 10 next sell 10", buy, sell, nextSide, nextPrice)
	}
	p.LastTradeSide = "sell"
	p.LastTradePrice = 10
	buy, sell, nextSide, nextPrice = calcTSuggest(p)
	if nextSide != "buy" || nextPrice != 9.09 || buy != 9.09 || sell != 11 {
		t.Fatalf("grid after sell = buy %v sell %v next %s %v, want buy 9.09 sell 11 next buy 9.09", buy, sell, nextSide, nextPrice)
	}
}
