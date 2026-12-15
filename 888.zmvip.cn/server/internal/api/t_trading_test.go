package api

import "testing"

func TestCalcTSuggestGrid(t *testing.T) {
	p := tTradingPlan{Ratio: 10, BasePrice: 10, SuggestMode: "grid", LastTradePrice: 15, LastTradeSide: "buy"}
	buy, sell, nextSide, nextPrice := calcTSuggest(p)
	if buy != 13.31 || sell != 16.11 {
		t.Fatalf("grid buy/sell = %v/%v, want 13.31/16.11", buy, sell)
	}
	if nextSide != "sell" || nextPrice != 16.11 {
		t.Fatalf("grid next = %v/%v, want sell/16.11", nextSide, nextPrice)
	}
}

func TestCalcTSuggestDirection(t *testing.T) {
	p := tTradingPlan{Ratio: 10, SuggestMode: "direction", LastTradePrice: 15, LastTradeSide: "buy"}
	_, sell, nextSide, nextPrice := calcTSuggest(p)
	if sell != 16.5 || nextSide != "sell" || nextPrice != 16.5 {
		t.Fatalf("buy direction = sell %v next %v/%v, want 16.5/sell/16.5", sell, nextSide, nextPrice)
	}
	p.LastTradeSide = "sell"
	buy, _, nextSide, nextPrice := calcTSuggest(p)
	if buy != 13.5 || nextSide != "buy" || nextPrice != 13.5 {
		t.Fatalf("sell direction = buy %v next %v/%v, want 13.5/buy/13.5", buy, nextSide, nextPrice)
	}
}
