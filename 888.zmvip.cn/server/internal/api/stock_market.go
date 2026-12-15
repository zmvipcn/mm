package api

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strconv"
	"strings"

	"golang.org/x/text/encoding/simplifiedchinese"
)

type stockSuggestion struct {
	Code    string `json:"code"`
	Name    string `json:"name"`
	Market  string `json:"market"`
	QuoteID string `json:"quote_id"`
}

type emSearchResponse struct {
	QuotationCodeTable struct {
		Data []struct {
			Code             string `json:"Code"`
			Name             string `json:"Name"`
			MktNum           string `json:"MktNum"`
			Classify         string `json:"Classify"`
			SecurityTypeName string `json:"SecurityTypeName"`
		} `json:"Data"`
	} `json:"QuotationCodeTable"`
}

func normalizeStockCode(input string) (market string, digits string) {
	code := strings.ToUpper(strings.TrimSpace(input))
	switch {
	case strings.HasPrefix(code, "SH"):
		return "SH", strings.TrimPrefix(code, "SH")
	case strings.HasPrefix(code, "SZ"):
		return "SZ", strings.TrimPrefix(code, "SZ")
	case strings.HasPrefix(code, "BJ"):
		return "BJ", strings.TrimPrefix(code, "BJ")
	}
	switch {
	case strings.HasPrefix(code, "92"):
		return "BJ", code
	case strings.HasPrefix(code, "6"), strings.HasPrefix(code, "9"), strings.HasPrefix(code, "5"):
		return "SH", code
	case strings.HasPrefix(code, "8"), strings.HasPrefix(code, "4"):
		return "BJ", code
	default:
		return "SZ", code
	}
}

func marketFromEastmoney(mktNum, typeName string) string {
	switch {
	case strings.Contains(typeName, "沪"):
		return "SH"
	case strings.Contains(typeName, "深"):
		return "SZ"
	case strings.Contains(typeName, "京"):
		return "BJ"
	}
	if mktNum == "1" {
		return "SH"
	}
	return "SZ"
}

func (a *App) stockSearch(w http.ResponseWriter, r *http.Request) {
	keyword := strings.TrimSpace(r.URL.Query().Get("keyword"))
	if keyword == "" {
		ok(w, []stockSuggestion{})
		return
	}
	if len([]rune(keyword)) > 20 {
		keyword = string([]rune(keyword)[:20])
	}
	apiURL := "https://searchapi.eastmoney.com/api/suggest/get?input=" + url.QueryEscape(keyword) +
		"&type=14&token=D43BF722C8E33BDC906FB84D85E326E8&count=10"
	req, err := http.NewRequestWithContext(r.Context(), http.MethodGet, apiURL, nil)
	if err != nil {
		fail(w, 500, 500, "搜索股票失败")
		return
	}
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
	resp, err := indexHTTPClient.Do(req)
	if err != nil {
		fail(w, 502, 502, "股票搜索服务暂不可用")
		return
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		fail(w, 502, 502, "股票搜索服务暂不可用")
		return
	}
	var parsed emSearchResponse
	if err := json.NewDecoder(io.LimitReader(resp.Body, 256*1024)).Decode(&parsed); err != nil {
		fail(w, 502, 502, "股票搜索数据解析失败")
		return
	}
	result := make([]stockSuggestion, 0, len(parsed.QuotationCodeTable.Data))
	for _, item := range parsed.QuotationCodeTable.Data {
		if item.Classify != "AStock" || item.Code == "" {
			continue
		}
		market := marketFromEastmoney(item.MktNum, item.SecurityTypeName)
		result = append(result, stockSuggestion{
			Code:    market + item.Code,
			Name:    item.Name,
			Market:  market,
			QuoteID: strings.TrimSpace(item.MktNum) + "." + item.Code,
		})
		if len(result) >= 10 {
			break
		}
	}
	ok(w, result)
}

func (a *App) stockQuote(w http.ResponseWriter, r *http.Request) {
	input := strings.TrimSpace(r.URL.Query().Get("code"))
	if input == "" {
		fail(w, 400, 400, "请提供股票代码")
		return
	}
	market, digits := normalizeStockCode(input)
	if digits == "" {
		fail(w, 400, 400, "股票代码不正确")
		return
	}
	tencentCode := strings.ToLower(market + digits)
	quote, err := fetchTencentStockQuote(r.Context(), tencentCode)
	if err != nil {
		fail(w, 502, 502, "实时行情获取失败："+err.Error())
		return
	}
	ok(w, map[string]any{
		"code":           market + digits,
		"name":           quote.Name,
		"current_price":  round2(quote.Current),
		"prev_close":     round2(quote.PrevClose),
		"change_percent": round2(quote.Change),
	})
}

type stockQuoteData struct {
	Name      string
	Current   float64
	PrevClose float64
	Change    float64
}

func parseTencentStockQuoteBody(parts []string) (stockQuoteData, bool) {
	if len(parts) < 33 || strings.TrimSpace(parts[1]) == "" {
		return stockQuoteData{}, false
	}
	current, err1 := strconv.ParseFloat(strings.TrimSpace(parts[3]), 64)
	prev, err2 := strconv.ParseFloat(strings.TrimSpace(parts[4]), 64)
	change, err3 := strconv.ParseFloat(strings.TrimSpace(parts[32]), 64)
	if err1 != nil || err2 != nil || err3 != nil {
		return stockQuoteData{}, false
	}
	if current <= 0 {
		return stockQuoteData{}, false
	}
	return stockQuoteData{Name: strings.TrimSpace(parts[1]), Current: current, PrevClose: prev, Change: change}, true
}

func fetchTencentStockQuoteRaw(ctx context.Context, code string) (string, error) {
	url := "http://qt.gtimg.cn/q=" + code
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return "", err
	}
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
	resp, err := indexHTTPClient.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("status %d", resp.StatusCode)
	}
	raw, err := io.ReadAll(io.LimitReader(resp.Body, 256*1024))
	if err != nil {
		return "", err
	}
	decoded, err := simplifiedchinese.GBK.NewDecoder().Bytes(raw)
	if err != nil {
		decoded = raw
	}
	return string(decoded), nil
}

func extractTencentQuoteBody(line string) (string, bool) {
	line = strings.TrimSpace(line)
	eq := strings.Index(line, "=\"")
	if eq < 0 {
		return "", false
	}
	body := line[eq+2:]
	if end := strings.LastIndex(body, "\""); end >= 0 {
		body = body[:end]
	}
	return body, true
}

func fetchTencentStockQuote(ctx context.Context, code string) (stockQuoteData, error) {
	text, err := fetchTencentStockQuoteRaw(ctx, code)
	if err != nil {
		return stockQuoteData{}, err
	}
	body, ok := extractTencentQuoteBody(text)
	if !ok {
		return stockQuoteData{}, fmt.Errorf("未找到该股票")
	}
	parts := strings.Split(body, "~")
	quote, ok := parseTencentStockQuoteBody(parts)
	if !ok {
		if len(parts) >= 33 && strings.TrimSpace(parts[1]) != "" {
			return stockQuoteData{}, fmt.Errorf("该股票暂无实时行情（可能停牌）")
		}
		return stockQuoteData{}, fmt.Errorf("未找到该股票")
	}
	return quote, nil
}

func fetchTencentStockQuotes(ctx context.Context, codes []string) map[string]stockQuoteData {
	result := map[string]stockQuoteData{}
	for start := 0; start < len(codes); start += 60 {
		end := start + 60
		if end > len(codes) {
			end = len(codes)
		}
		chunk := codes[start:end]
		text, err := fetchTencentStockQuoteRaw(ctx, strings.Join(chunk, ","))
		if err != nil {
			continue
		}
		for _, line := range strings.Split(text, ";") {
			line = strings.TrimSpace(line)
			if !strings.HasPrefix(line, "v_") {
				continue
			}
			eq := strings.Index(line, "=")
			if eq < 0 {
				continue
			}
			key := strings.TrimSpace(line[2:eq])
			body, ok := extractTencentQuoteBody(line)
			if !ok {
				continue
			}
			quote, ok := parseTencentStockQuoteBody(strings.Split(body, "~"))
			if ok {
				result[key] = quote
			}
		}
	}
	return result
}

func lookupTencentQuote(ctx context.Context, stockCode string) (stockQuoteData, bool) {
	market, digits := normalizeStockCode(stockCode)
	if digits == "" {
		return stockQuoteData{}, false
	}
	quote, err := fetchTencentStockQuote(ctx, strings.ToLower(market+digits))
	if err != nil {
		return stockQuoteData{}, false
	}
	return quote, true
}
