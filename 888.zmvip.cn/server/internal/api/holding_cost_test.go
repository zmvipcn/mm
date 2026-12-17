package api

import (
	"math"
	"testing"
)

func TestApplyHoldingTradeIncludesFees(t *testing.T) {
	shares, cost := applyHoldingTrade(0, 0, "buy", 10, 100, 5)
	if math.Abs(shares-100) > 1e-9 || math.Abs(cost-1005) > 1e-9 {
		t.Fatalf("buy: shares=%v cost=%v, want 100, 1005", shares, cost)
	}
	shares, cost = applyHoldingTrade(shares, cost, "sell", 12, 50, 3)
	if math.Abs(shares-50) > 1e-9 || math.Abs(cost-502.5) > 1e-9 {
		t.Fatalf("sell: shares=%v cost=%v, want 50, 502.5", shares, cost)
	}
	shares, cost = applyHoldingTrade(shares, cost, "buy", 11, 100, 5)
	if math.Abs(shares-150) > 1e-9 || math.Abs(cost-1607.5) > 1e-9 {
		t.Fatalf("rebuy: shares=%v cost=%v, want 150, 1607.5", shares, cost)
	}
}

func TestApplyHoldingTradeFullSellClearsCost(t *testing.T) {
	shares, cost := applyHoldingTrade(100, 1005, "sell", 12, 100, 3)
	if shares != 0 || cost != 0 {
		t.Fatalf("full sell: shares=%v cost=%v, want 0, 0", shares, cost)
	}
}
