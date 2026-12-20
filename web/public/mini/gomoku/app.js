(function () {
  'use strict'

  var SIZE = 15
  var EMPTY = 0
  var BLACK = 1
  var WHITE = 2
  var STATS_KEY = 'mm_gomoku_stats_v1'
  var DIRS = [
    [1, 0],
    [0, 1],
    [1, 1],
    [1, -1]
  ]

  var canvas = document.getElementById('board')
  var ctx = canvas.getContext('2d')
  var els = {
    status: document.getElementById('status'),
    moveCount: document.getElementById('move-count'),
    turnDot: document.getElementById('turn-dot'),
    result: document.getElementById('result'),
    resultTitle: document.getElementById('result-title'),
    resultDesc: document.getElementById('result-desc'),
    scoreWin: document.getElementById('score-win'),
    scoreLose: document.getElementById('score-lose'),
    scoreDraw: document.getElementById('score-draw'),
    modeBtn: document.getElementById('mode-btn'),
    undoBtn: document.getElementById('undo'),
    restartBtn: document.getElementById('restart'),
    againBtn: document.getElementById('again'),
    hint: document.getElementById('hint'),
    scoreboard: document.getElementById('scoreboard')
  }

  var state = {
    board: createBoard(),
    current: BLACK,
    mode: 'ai',
    over: false,
    winner: EMPTY,
    history: [],
    last: null,
    winLine: null,
    aiThinking: false,
    aiSeq: 0,
    scored: false,
    metrics: { size: 0, pad: 0, gap: 0 }
  }

  var stats = loadStats()

  function createBoard() {
    var board = []
    for (var r = 0; r < SIZE; r++) {
      var row = []
      for (var c = 0; c < SIZE; c++) row.push(EMPTY)
      board.push(row)
    }
    return board
  }

  function inBoard(r, c) {
    return r >= 0 && r < SIZE && c >= 0 && c < SIZE
  }

  function loadStats() {
    var fallback = { win: 0, lose: 0, draw: 0 }
    try {
      var raw = localStorage.getItem(STATS_KEY)
      if (!raw) return fallback
      var parsed = JSON.parse(raw)
      return {
        win: Number(parsed.win) || 0,
        lose: Number(parsed.lose) || 0,
        draw: Number(parsed.draw) || 0
      }
    } catch (err) {
      return fallback
    }
  }

  function saveStats() {
    try {
      localStorage.setItem(STATS_KEY, JSON.stringify(stats))
    } catch (err) {
      /* ignore */
    }
  }

  function renderStats() {
    els.scoreWin.textContent = String(stats.win)
    els.scoreLose.textContent = String(stats.lose)
    els.scoreDraw.textContent = String(stats.draw)
  }

  function toast(text) {
    if (window.MM && typeof window.MM.invoke === 'function') {
      try {
        var p = window.MM.invoke('toast', { text: text })
        if (p && typeof p.catch === 'function') p.catch(function () {})
      } catch (err) {
        /* ignore */
      }
    }
  }

  function resetGame() {
    state.board = createBoard()
    state.current = BLACK
    state.over = false
    state.winner = EMPTY
    state.history = []
    state.last = null
    state.winLine = null
    state.aiThinking = false
    state.aiSeq++
    state.scored = false
    els.result.hidden = true
    updateStatus()
    renderStats()
    draw()
  }

  function updateStatus() {
    var who = state.current === BLACK ? '黑棋' : '白棋'
    if (state.over) {
      if (state.winner === EMPTY) {
        els.status.textContent = '平局'
      } else if (state.mode === 'ai') {
        els.status.textContent = state.winner === BLACK ? '你赢了' : 'AI 获胜'
      } else {
        els.status.textContent = state.winner === BLACK ? '黑棋胜' : '白棋胜'
      }
    } else if (state.aiThinking) {
      els.status.textContent = 'AI 思考中…'
    } else if (state.mode === 'ai') {
      els.status.textContent = state.current === BLACK ? '轮到你（黑棋）' : 'AI 回合'
    } else {
      els.status.textContent = '轮到' + who
    }

    var dotPlayer = state.over ? state.winner : state.current
    els.turnDot.className = 'turn-dot ' + (dotPlayer === WHITE ? 'white' : 'black')
    els.moveCount.textContent = '第 ' + state.history.length + ' 手'
    els.hint.textContent =
      state.mode === 'ai'
        ? '人机模式你执黑先行 · 五子连珠即胜'
        : '双人模式：黑棋先行，轮流落子'
    els.modeBtn.textContent = state.mode === 'ai' ? '人机对战' : '双人对战'
    els.scoreboard.style.opacity = state.mode === 'ai' ? '1' : '0.55'
  }

  function resizeCanvas() {
    var rect = canvas.getBoundingClientRect()
    var size = Math.max(1, Math.round(rect.width))
    var dpr = Math.min(window.devicePixelRatio || 1, 2.5)
    canvas.width = Math.round(size * dpr)
    canvas.height = Math.round(size * dpr)
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    state.metrics.size = size
    state.metrics.pad = size * 0.055
    state.metrics.gap = (size - state.metrics.pad * 2) / (SIZE - 1)
    draw()
  }

  function draw() {
    var size = state.metrics.size
    if (!size) return
    var pad = state.metrics.pad
    var gap = state.metrics.gap
    var span = gap * (SIZE - 1)

    ctx.clearRect(0, 0, size, size)

    var bg = ctx.createLinearGradient(0, 0, size, size)
    bg.addColorStop(0, '#eccd96')
    bg.addColorStop(0.55, '#e2bf80')
    bg.addColorStop(1, '#d3aa64')
    ctx.fillStyle = bg
    ctx.fillRect(0, 0, size, size)

    ctx.strokeStyle = 'rgba(92, 63, 22, 0.42)'
    ctx.lineWidth = Math.max(0.6, size * 0.0016)
    for (var i = 0; i < SIZE; i++) {
      var p = pad + i * gap
      ctx.beginPath()
      ctx.moveTo(p, pad)
      ctx.lineTo(p, pad + span)
      ctx.stroke()
      ctx.beginPath()
      ctx.moveTo(pad, p)
      ctx.lineTo(pad + span, p)
      ctx.stroke()
    }

    ctx.strokeStyle = 'rgba(80, 54, 18, 0.72)'
    ctx.lineWidth = Math.max(1, size * 0.0026)
    ctx.strokeRect(pad, pad, span, span)

    var stars = [
      [3, 3],
      [3, 11],
      [11, 3],
      [11, 11],
      [7, 7]
    ]
    ctx.fillStyle = 'rgba(72, 48, 14, 0.78)'
    for (var s = 0; s < stars.length; s++) {
      ctx.beginPath()
      ctx.arc(pad + stars[s][0] * gap, pad + stars[s][1] * gap, Math.max(1.6, gap * 0.08), 0, Math.PI * 2)
      ctx.fill()
    }

    for (var r = 0; r < SIZE; r++) {
      for (var c = 0; c < SIZE; c++) {
        if (state.board[r][c] !== EMPTY) drawStone(r, c, state.board[r][c], pad, gap)
      }
    }

    if (state.winLine) {
      ctx.strokeStyle = 'rgba(214, 48, 49, 0.92)'
      ctx.lineWidth = Math.max(2, gap * 0.14)
      for (var w = 0; w < state.winLine.length; w++) {
        var cell = state.winLine[w]
        ctx.beginPath()
        ctx.arc(pad + cell.c * gap, pad + cell.r * gap, gap * 0.4, 0, Math.PI * 2)
        ctx.stroke()
      }
    }

    if (state.last) {
      var lx = pad + state.last.c * gap
      var ly = pad + state.last.r * gap
      ctx.beginPath()
      ctx.arc(lx, ly, gap * 0.17, 0, Math.PI * 2)
      ctx.fillStyle = state.last.player === BLACK ? '#f2c14e' : '#d63031'
      ctx.fill()
    }
  }

  function drawStone(r, c, player, pad, gap) {
    var x = pad + c * gap
    var y = pad + r * gap
    var rad = gap * 0.44

    ctx.beginPath()
    ctx.arc(x, y + rad * 0.14, rad * 0.98, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(70, 46, 12, 0.2)'
    ctx.fill()

    var grad = ctx.createRadialGradient(x - rad * 0.34, y - rad * 0.36, rad * 0.12, x, y, rad)
    if (player === BLACK) {
      grad.addColorStop(0, '#6f6f6f')
      grad.addColorStop(0.45, '#2b2b2b')
      grad.addColorStop(1, '#050505')
    } else {
      grad.addColorStop(0, '#ffffff')
      grad.addColorStop(0.68, '#f4f2ec')
      grad.addColorStop(1, '#c8c3b8')
    }
    ctx.beginPath()
    ctx.arc(x, y, rad, 0, Math.PI * 2)
    ctx.fillStyle = grad
    ctx.fill()
    ctx.strokeStyle = player === BLACK ? 'rgba(0, 0, 0, 0.45)' : 'rgba(140, 134, 122, 0.55)'
    ctx.lineWidth = Math.max(0.5, rad * 0.06)
    ctx.stroke()
  }

  function findWinLine(r0, c0, player) {
    for (var d = 0; d < DIRS.length; d++) {
      var dr = DIRS[d][0]
      var dc = DIRS[d][1]
      var cells = [{ r: r0, c: c0 }]
      for (var side = 1; side >= -1; side -= 2) {
        var rr = r0 + dr * side
        var cc = c0 + dc * side
        while (inBoard(rr, cc) && state.board[rr][cc] === player) {
          cells.push({ r: rr, c: cc })
          rr += dr * side
          cc += dc * side
        }
      }
      if (cells.length >= 5) return cells
    }
    return null
  }

  function place(r, c, player) {
    if (state.over || !inBoard(r, c) || state.board[r][c] !== EMPTY) return false
    state.board[r][c] = player
    state.history.push({ r: r, c: c, player: player })
    state.last = { r: r, c: c, player: player }

    var line = findWinLine(r, c, player)
    if (line) {
      state.over = true
      state.winner = player
      state.winLine = line
      finishGame()
      return true
    }

    if (state.history.length === SIZE * SIZE) {
      state.over = true
      state.winner = EMPTY
      state.winLine = null
      finishGame()
      return true
    }

    state.current = player === BLACK ? WHITE : BLACK
    updateStatus()
    draw()

    if (state.mode === 'ai' && state.current === WHITE) scheduleAi()
    return true
  }

  function finishGame() {
    if (state.mode === 'ai' && !state.scored) {
      if (state.winner === BLACK) stats.win++
      else if (state.winner === WHITE) stats.lose++
      else stats.draw++
      state.scored = true
      saveStats()
      renderStats()
    }
    updateStatus()
    draw()
    showResult()
  }

  function showResult() {
    var title
    var desc
    if (state.winner === EMPTY) {
      title = '平局'
      desc = '棋盘已满，势均力敌。'
    } else if (state.mode === 'ai') {
      title = state.winner === BLACK ? '你赢了' : 'AI 获胜'
      desc = state.winner === BLACK ? '漂亮，五子连珠！' : '再来一局找回场子？'
    } else {
      title = state.winner === BLACK ? '黑棋胜' : '白棋胜'
      desc = '五子连珠，本局结束。'
    }
    els.resultTitle.textContent = title
    els.resultDesc.textContent = desc
    els.result.hidden = false
    toast(title)
  }

  function scheduleAi() {
    state.aiThinking = true
    updateStatus()
    draw()
    var seq = ++state.aiSeq
    window.setTimeout(function () {
      if (seq !== state.aiSeq || state.over) {
        state.aiThinking = false
        return
      }
      var move = chooseAiMove()
      state.aiThinking = false
      if (move) place(move.r, move.c, WHITE)
      else updateStatus()
    }, 220)
  }

  function collectCandidates() {
    if (!state.history.length) return [{ r: 7, c: 7 }]
    var seen = {}
    var list = []
    for (var i = 0; i < state.history.length; i++) {
      var stone = state.history[i]
      for (var dr = -2; dr <= 2; dr++) {
        for (var dc = -2; dc <= 2; dc++) {
          var r = stone.r + dr
          var c = stone.c + dc
          if (!inBoard(r, c) || state.board[r][c] !== EMPTY) continue
          var key = r + ':' + c
          if (seen[key]) continue
          seen[key] = true
          list.push({ r: r, c: c })
        }
      }
    }
    return list
  }

  function patternScore(count, openEnds) {
    if (count >= 5) return 10000000
    if (count === 4) {
      if (openEnds >= 2) return 1000000
      if (openEnds === 1) return 120000
      return 0
    }
    if (count === 3) {
      if (openEnds >= 2) return 52000
      if (openEnds === 1) return 5200
      return 0
    }
    if (count === 2) {
      if (openEnds >= 2) return 3200
      if (openEnds === 1) return 320
      return 0
    }
    if (count === 1) {
      if (openEnds >= 2) return 60
      if (openEnds === 1) return 8
      return 0
    }
    return 0
  }

  function evaluatePoint(r0, c0, player) {
    var total = 0
    for (var d = 0; d < DIRS.length; d++) {
      var dr = DIRS[d][0]
      var dc = DIRS[d][1]
      var count = 1
      var open = 0

      var r = r0 + dr
      var c = c0 + dc
      while (inBoard(r, c) && state.board[r][c] === player) {
        count++
        r += dr
        c += dc
      }
      if (inBoard(r, c) && state.board[r][c] === EMPTY) open++

      r = r0 - dr
      c = c0 - dc
      while (inBoard(r, c) && state.board[r][c] === player) {
        count++
        r -= dr
        c -= dc
      }
      if (inBoard(r, c) && state.board[r][c] === EMPTY) open++

      total += patternScore(count, open)
    }
    return total
  }

  function wouldWin(r, c, player) {
    state.board[r][c] = player
    var win = !!findWinLine(r, c, player)
    state.board[r][c] = EMPTY
    return win
  }

  function chooseAiMove() {
    var candidates = collectCandidates()
    if (!candidates.length) return null

    for (var i = 0; i < candidates.length; i++) {
      if (wouldWin(candidates[i].r, candidates[i].c, WHITE)) return candidates[i]
    }
    for (var j = 0; j < candidates.length; j++) {
      if (wouldWin(candidates[j].r, candidates[j].c, BLACK)) return candidates[j]
    }

    var best = null
    var bestScore = -Infinity
    for (var k = 0; k < candidates.length; k++) {
      var cand = candidates[k]
      var attack = evaluatePoint(cand.r, cand.c, WHITE)
      var defend = evaluatePoint(cand.r, cand.c, BLACK)
      var center = 14 - (Math.abs(cand.r - 7) + Math.abs(cand.c - 7))
      var score = attack * 1.08 + defend * 0.96 + center * 2 + Math.random() * 4
      if (score > bestScore) {
        bestScore = score
        best = cand
      }
    }
    return best
  }

  function onPointer(event) {
    if (state.over || state.aiThinking) return
    if (state.mode === 'ai' && state.current !== BLACK) return
    event.preventDefault()
    var rect = canvas.getBoundingClientRect()
    var x = event.clientX - rect.left
    var y = event.clientY - rect.top
    var pad = state.metrics.pad
    var gap = state.metrics.gap
    if (!gap) return
    var col = Math.round((x - pad) / gap)
    var row = Math.round((y - pad) / gap)
    if (!inBoard(row, col)) return
    var cx = pad + col * gap
    var cy = pad + row * gap
    if (Math.hypot(x - cx, y - cy) > gap * 0.62) return
    if (state.board[row][col] !== EMPTY) return
    place(row, col, state.current)
  }

  function undo() {
    if (!state.history.length) return
    state.aiSeq++
    state.aiThinking = false
    state.over = false
    state.winner = EMPTY
    state.winLine = null
    els.result.hidden = true

    var removeCount = 1
    if (state.mode === 'ai' && state.history.length % 2 === 0) removeCount = 2
    for (var i = 0; i < removeCount && state.history.length; i++) {
      var move = state.history.pop()
      state.board[move.r][move.c] = EMPTY
    }

    state.last = state.history.length ? state.history[state.history.length - 1] : null
    state.current = state.mode === 'ai' ? BLACK : state.last ? (state.last.player === BLACK ? WHITE : BLACK) : BLACK
    updateStatus()
    draw()
  }

  function toggleMode() {
    state.mode = state.mode === 'ai' ? 'local' : 'ai'
    resetGame()
    toast(state.mode === 'ai' ? '已切换人机对战' : '已切换双人对战')
  }

  els.modeBtn.addEventListener('click', toggleMode)
  els.undoBtn.addEventListener('click', undo)
  els.restartBtn.addEventListener('click', resetGame)
  els.againBtn.addEventListener('click', resetGame)
  canvas.addEventListener('pointerdown', onPointer)
  canvas.addEventListener('contextmenu', function (event) {
    event.preventDefault()
  })

  var resizeTimer = 0
  function scheduleResize() {
    window.clearTimeout(resizeTimer)
    resizeTimer = window.setTimeout(resizeCanvas, 60)
  }
  window.addEventListener('resize', scheduleResize)
  window.addEventListener('orientationchange', scheduleResize)
  if (typeof ResizeObserver !== 'undefined') {
    new ResizeObserver(scheduleResize).observe(canvas)
  }

  resetGame()
  window.requestAnimationFrame(resizeCanvas)
  renderStats()
})()
