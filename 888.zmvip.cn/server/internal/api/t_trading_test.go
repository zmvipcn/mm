package api

import "testing"

func TestCalcTTradeFeeDefaultAndCustom(t *testing.T) {
	p := &tTradingPlan{
		FeeRate:         0.03,
		MinFee:          5,
		StampDutyRate:   0.05,
		TransferFeeRate: 0.001,
	}
	total, commission, stamp, transfer := calcTTradeFee(p, "buy", 10, 100)
	if commission != 5 || transfer != 0.01 || stamp != 0 || total != 5.01 {
		t.Fatalf("buy default fee = %v (%v/%v/%v), want 5.01 (5/0.01/0)", total, commission, transfer, stamp)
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
