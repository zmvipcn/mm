package api

import (
	"encoding/json"
	"testing"
	"time"
)

func TestParseSystemCronMatches(t *testing.T) {
	base := time.Date(2026, 12, 14, 9, 30, 0, 0, time.Local) // Monday
	cases := []struct {
		expr string
		when time.Time
		want bool
	}{
		{"* * * * *", base, true},
		{"*/5 * * * *", time.Date(2026, 12, 14, 9, 35, 0, 0, time.Local), true},
		{"*/5 * * * *", time.Date(2026, 12, 14, 9, 33, 0, 0, time.Local), false},
		{"30 9 * * 1-5", base, true},
		{"30 9 * * 0", base, false},
		{"0 0 1 1 *", time.Date(2027, 1, 1, 0, 0, 0, 0, time.Local), true},
	}
	for _, tc := range cases {
		cron, err := parseSystemCron(tc.expr)
		if err != nil {
			t.Fatalf("parse %q: %v", tc.expr, err)
		}
		if got := cron.matches(tc.when); got != tc.want {
			t.Fatalf("expr %q at %v = %v, want %v", tc.expr, tc.when, got, tc.want)
		}
	}
	if _, err := parseSystemCron("bad"); err == nil {
		t.Fatal("expected invalid cron to fail")
	}
}

func TestEventMatches(t *testing.T) {
	if !eventMatches("*", "fund.buy") {
		t.Fatal("wildcard should match")
	}
	if !eventMatches("fund.buy, fund.sell", "fund.sell") {
		t.Fatal("comma list should match")
	}
	if eventMatches("fund.buy", "fund.sell") {
		t.Fatal("different event should not match")
	}
}

func TestRenderSystemTemplate(t *testing.T) {
	req := systemPushReq{
		Event:   "fund.dividend",
		Title:   "默认标题",
		Content: "默认内容",
		Link:    "https://888.zmvip.cn/x",
		Data:    map[string]any{"product": "测试基金", "amount": 12.5},
	}
	got := renderSystemTemplate("{{title}} / {{data.product}} / {{data.amount}}", req)
	if got != "默认标题 / 测试基金 / 12.5" {
		t.Fatalf("unexpected template output: %q", got)
	}
}

func TestSystemJSONArrayNormalize(t *testing.T) {
	raw, err := systemJSONArray(json.RawMessage(`["fund.buy"," fund.buy ","fund.sell"]`), 10)
	if err != nil {
		t.Fatal(err)
	}
	var list []string
	if err := json.Unmarshal(raw, &list); err != nil {
		t.Fatal(err)
	}
	if len(list) != 2 || list[0] != "fund.buy" || list[1] != "fund.sell" {
		t.Fatalf("unexpected normalized list: %v", list)
	}
}
