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
    scoreboard: document.getElementById('scoreboard'),
    timer: document.getElementById('turn-timer'),
    onlinePanel: document.getElementById('online-panel'),
    onlineInfo: document.getElementById('online-info'),
    roomCode: document.getElementById('room-code'),
    matchBtn: document.getElementById('match-btn'),
    joinBtn: document.getElementById('join-btn'),
    leaveBtn: document.getElementById('leave-btn'),
    joinRow: document.getElementById('join-row'),
    joinCode: document.getElementById('join-code'),
    joinConfirm: document.getElementById('join-confirm')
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
    metrics: { size: 0, pad: 0, gap: 0 },
    deadline: 0,
    online: {
      token: '',
      room: null,
      busy: false,
      pollTimer: 0,
      scoredKey: '',
      bridgeReady: false
    }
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
    state.deadline = Date.now() + 30000
    els.result.hidden = true
    updateStatus()
    renderStats()
    draw()
  }

  function updateStatus() {
    var who = state.current === BLACK ? '黑棋' : '白棋'
    var myColor = state.online && state.online.room ? state.online.room.my_color : 0
    if (state.mode === 'online') {
      var room = state.online.room
      if (!room) {
        els.status.textContent = '联机对战'
        els.hint.textContent = '联机模式：快速匹配或输入房间号加入好友对战'
        els.scoreWin.parentNode.parentNode.style.opacity = '0.55'
      } else if (room.status === 'waiting') {
        els.status.textContent = '等待对手加入'
        els.hint.textContent = '把房间号 ' + room.code + ' 告诉好友，或等待匹配'
      } else if (room.status === 'finished') {
        var title = onlineResultTitle(room)
        els.status.textContent = title
        els.hint.textContent = '本局结束，可点击「再来一局」请求重赛'
      } else if (state.over) {
        els.status.textContent = onlineResultTitle(room)
      } else if (room.turn === myColor) {
        els.status.textContent = '轮到你落子（' + (myColor === BLACK ? '黑棋' : '白棋') + '）'
        els.hint.textContent = '联机对战：每步限时 30 秒，超时判负'
      } else {
        els.status.textContent = '等待对方落子…'
        els.hint.textContent = '联机对战：每步限时 30 秒，超时判负'
      }
    } else if (state.over) {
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
    if (state.online && state.online.room && state.online.room.status !== 'playing') {
      dotPlayer = state.online.room.my_color || BLACK
    }
    els.turnDot.className = 'turn-dot ' + (dotPlayer === WHITE ? 'white' : 'black')
    els.moveCount.textContent = '第 ' +
      (state.online && state.online.room ? state.online.room.move_count : state.history.length) + ' 手'
    if (!state.online || !state.online.room) {
      els.hint.textContent =
        state.mode === 'ai'
          ? '人机模式你执黑先行 · 每步限时 30 秒 · 五子连珠即胜'
          : state.mode === 'local'
            ? '双人模式：黑棋先行，轮流落子 · 每步限时 30 秒'
            : els.hint.textContent
    }
    els.modeBtn.textContent =
      state.mode === 'ai' ? '人机对战' : state.mode === 'local' ? '双人对战' : '联机对战'
    els.scoreboard.style.opacity = state.mode === 'ai' ? '1' : '0.55'
    els.undoBtn.style.display = state.mode === 'online' ? 'none' : ''
    els.restartBtn.textContent = state.mode === 'online' ? '离开/重开' : '重新开始'
    els.onlinePanel.hidden = state.mode !== 'online'
    renderOnlinePanel()
    updateTimerDisplay()
  }

  function onlineResultTitle(room) {
    if (!room) return ''
    if (room.winner === 0) return '平局'
    if (room.winner === room.my_color) return '你赢了'
    return '对方获胜'
  }

  function renderOnlinePanel() {
    var online = state.online
    var room = online.room
    if (state.mode !== 'online') return
    els.roomCode.hidden = !room || !room.code
    els.roomCode.textContent = room && room.code ? '房间 ' + room.code : ''
    els.leaveBtn.hidden = !room
    els.joinRow.hidden = !online.showJoin
    els.matchBtn.disabled = !!online.busy || !online.token
    els.joinBtn.disabled = !!online.busy || !online.token
    if (!online.token) {
      els.onlineInfo.textContent = '请先登录并打开原生 App 使用联机功能'
    } else if (!room) {
      els.onlineInfo.textContent = '快速匹配，或输入房间号邀请好友'
    } else if (room.status === 'waiting') {
      els.onlineInfo.textContent = '等待对手加入… 房间号 ' + room.code
    } else if (room.status === 'playing') {
      els.onlineInfo.textContent = (room.my_color === BLACK ? '你执黑' : '你执白') +
        ' · ' + room.host_name + ' vs ' + (room.guest_name || '等待加入')
    } else if (room.status === 'finished') {
      els.onlineInfo.textContent = (room.host_rematch || room.guest_rematch)
        ? '已请求再来一局，等待对方确认…'
        : '本局结束'
    }
  }

  function updateTimerDisplay() {
    if (!els.timer) return
    var left = 0
    if (state.mode === 'online') {
      var room = state.online.room
      if (room && room.status === 'playing') {
        left = Math.max(0, state.deadline - Date.now())
      }
    } else if (!state.over && state.deadline) {
      left = Math.max(0, state.deadline - Date.now())
    }
    var sec = Math.ceil(left / 1000)
    els.timer.textContent = state.over && state.mode !== 'online' ? '—' : sec + 's'
    els.timer.className = 'timer' + (sec <= 10 && left > 0 ? ' warn' : '')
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
    state.deadline = Date.now() + 30000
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
    if (state.mode === 'online') {
      var room = state.online.room
      title = onlineResultTitle(room || { winner: 0, my_color: 0 })
      if (room && room.winner === 0) {
        desc = '棋盘已满，势均力敌。'
      } else if (room && room.turn_left_ms === 0 && room.winner !== 0) {
        desc = '对方超时或正常结束，点击再来一局。'
      } else {
        desc = '五子连珠，本局结束。点击再来一局请求重赛。'
      }
      els.againBtn.textContent = '再来一局'
    } else if (state.winner === EMPTY) {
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
    if (state.mode === 'online') {
      var room = state.online.room
      if (!room || room.status !== 'playing' || state.online.busy) return
      if (room.turn !== room.my_color) {
        toast('还没轮到你落子')
        return
      }
    }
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
    if (state.mode === 'online') {
      sendOnlineMove(row, col)
      return
    }
    place(row, col, state.current)
  }

  function undo() {
    if (state.mode === 'online') {
      toast('联机对战不支持悔棋')
      return
    }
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
    if (state.mode === 'online') {
      leaveOnlineRoom(true)
    }
    state.mode = state.mode === 'ai' ? 'local' : state.mode === 'local' ? 'online' : 'ai'
    state.online.room = null
    state.online.scoredKey = ''
    stopOnlinePoll()
    if (state.mode === 'online') {
      resetOfflineBoard()
      updateStatus()
      draw()
      enterOnline()
      toast('已切换联机对战')
      return
    }
    resetGame()
    toast(state.mode === 'ai' ? '已切换人机对战' : '已切换双人对战')
  }

  function resetOfflineBoard() {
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
    state.deadline = Date.now() + 30000
    els.result.hidden = true
  }

  // ---------- 联机对战 ----------
  function safeParse(text) {
    try {
      return JSON.parse(text)
    } catch (err) {
      return null
    }
  }

  function bindBridge() {
    if (state.online.bridgeReady || !window.MMChannel) return state.online.bridgeReady
    var pending = {}
    var seq = 0
    window.MMChannel.onmessage = function (event) {
      var msg = typeof event.data === 'string' ? safeParse(event.data) : event.data
      if (!msg || !msg.id) return
      var task = pending[msg.id]
      if (!task) return
      delete pending[msg.id]
      if (msg.ok) task.resolve(msg.data)
      else task.reject(new Error(msg.message || '原生调用失败'))
    }
    window.__mmInvoke = function (api, params) {
      return new Promise(function (resolve, reject) {
        var id = ++seq
        pending[id] = { resolve: resolve, reject: reject }
        window.MMChannel.postMessage(JSON.stringify({ id: id, api: api, params: params || {} }))
        setTimeout(function () {
          if (pending[id]) {
            delete pending[id]
            reject(new Error('原生调用超时: ' + api))
          }
        }, 12000)
      })
    }
    state.online.bridgeReady = true
    return true
  }

  async function ensureToken() {
    if (state.online.token) return state.online.token
    for (var i = 0; i < 12; i++) {
      if (bindBridge()) break
      await new Promise(function (resolve) { setTimeout(resolve, 100) })
    }
    if (!state.online.bridgeReady) return ''
    try {
      var token = await invokeBridge('getToken')
      state.online.token = token || ''
    } catch (err) {
      state.online.token = ''
    }
    return state.online.token
  }

  function invokeBridge(api, params) {
    if (typeof window.__mmInvoke === 'function') return window.__mmInvoke(api, params)
    return Promise.reject(new Error('当前环境无原生桥'))
  }

  async function api(path, options) {
    var opts = options || {}
    var headers = {}
    if (state.online.token) headers.Authorization = 'Bearer ' + state.online.token
    if (opts.body) headers['Content-Type'] = 'application/json'
    var resp = await fetch(path, {
      method: opts.method || 'GET',
      headers: headers,
      body: opts.body
    })
    var body = await resp.json().catch(function () { return null })
    if (!resp.ok || (body && body.code !== 0)) {
      throw new Error((body && body.message) || '请求失败 HTTP ' + resp.status)
    }
    return body ? body.data : null
  }

  function emptyBoardString() {
    return new Array(SIZE * SIZE + 1).join('0')
  }

  function parseBoardString(text) {
    var board = createBoard()
    if (!text || text.length !== SIZE * SIZE) return board
    for (var r = 0; r < SIZE; r++) {
      for (var c = 0; c < SIZE; c++) {
        board[r][c] = Number(text[r * SIZE + c]) || 0
      }
    }
    return board
  }

  function parsePoints(text) {
    if (!text) return []
    return text.split(';').filter(Boolean).map(function (part) {
      var p = part.split(',')
      return { r: Number(p[0]), c: Number(p[1]), player: Number(p[2]) || 0 }
    })
  }

  function adoptOnlineRoom(room) {
    state.online.room = room
    if (!room) {
      resetOfflineBoard()
      updateStatus()
      draw()
      return
    }
    state.board = parseBoardString(room.board)
    var moves = parsePoints(room.history)
    state.history = moves
    state.last = moves.length ? moves[moves.length - 1] : null
    state.winLine = parsePoints(room.win_line)
    state.current = room.turn || BLACK
    state.over = room.status === 'finished'
    state.winner = room.winner || EMPTY
    state.aiThinking = false
    if (room.status === 'playing') {
      state.deadline = Date.now() + Math.max(0, room.turn_left_ms || 0)
      state.online.scoredKey = ''
    }
    if (room.status === 'finished') {
      var key = room.id + ':' + (room.history || '').length + ':' + room.winner
      if (state.online.scoredKey !== key) {
        state.online.scoredKey = key
        if (room.my_color && room.winner) {
          if (room.winner === room.my_color) stats.win++
          else stats.lose++
          saveStats()
          renderStats()
        }
      }
      state.deadline = 0
      showResult()
    } else {
      els.result.hidden = true
      state.winLine = state.winLine || null
    }
    if (room.status === 'playing' && room.turn === room.my_color && room.move_count === 0 &&
        room.turn_left_ms > 29000) {
      // 新开局提示
    }
    updateStatus()
    draw()
    startOnlinePoll()
  }

  async function enterOnline() {
    state.online.busy = true
    renderOnlinePanel()
    var token = await ensureToken()
    if (!token) {
      state.online.busy = false
      els.onlineInfo.textContent = '请在 App 内使用联机对战（未获取到登录凭证）'
      updateStatus()
      return
    }
    try {
      var data = await api('/api/mini/gomoku/rooms/current')
      adoptOnlineRoom(data && data.room ? data.room : null)
    } catch (err) {
      toast(err.message)
    } finally {
      state.online.busy = false
      updateStatus()
    }
  }

  async function startMatch() {
    if (state.online.busy) return
    if (!(await ensureToken())) {
      toast('请在 App 内使用联机对战')
      return
    }
    state.online.busy = true
    renderOnlinePanel()
    try {
      var data = await api('/api/mini/gomoku/rooms/match', { method: 'POST', body: '{}' })
      adoptOnlineRoom(data && data.room ? data.room : null)
      if (state.online.room && state.online.room.status === 'waiting') {
        toast('已创建房间：' + state.online.room.code + '，等待对手加入')
      } else {
        toast('匹配成功，开始对战')
      }
    } catch (err) {
      toast(err.message)
    } finally {
      state.online.busy = false
      updateStatus()
    }
  }

  async function joinRoom() {
    var code = (els.joinCode.value || '').replace(/\D/g, '').slice(0, 6)
    if (code.length !== 6) {
      toast('请输入 6 位房间号')
      return
    }
    if (state.online.busy) return
    if (!(await ensureToken())) {
      toast('请在 App 内使用联机对战')
      return
    }
    state.online.busy = true
    try {
      var data = await api('/api/mini/gomoku/rooms/join', {
        method: 'POST',
        body: JSON.stringify({ code: code })
      })
      adoptOnlineRoom(data && data.room ? data.room : null)
      els.joinCode.value = ''
      state.online.showJoin = false
      toast('已加入房间')
    } catch (err) {
      toast(err.message)
    } finally {
      state.online.busy = false
      updateStatus()
    }
  }

  async function leaveOnlineRoom(silent) {
    var room = state.online.room
    stopOnlinePoll()
    if (room && room.status !== 'finished' && state.online.token) {
      try {
        await api('/api/mini/gomoku/rooms/' + room.id + '/leave', { method: 'POST', body: '{}' })
      } catch (err) {
        /* ignore */
      }
    }
    state.online.room = null
    state.online.scoredKey = ''
    if (!silent) {
      resetOfflineBoard()
      updateStatus()
      draw()
      toast('已离开房间')
    }
  }

  async function sendOnlineMove(row, col) {
    var room = state.online.room
    if (!room || state.online.busy) return
    state.online.busy = true
    try {
      var data = await api('/api/mini/gomoku/rooms/' + room.id + '/move', {
        method: 'POST',
        body: JSON.stringify({ row: row, col: col })
      })
      adoptOnlineRoom(data && data.room ? data.room : null)
    } catch (err) {
      toast(err.message)
      // 同步一次最新状态，避免棋盘错位
      pollOnlineOnce()
    } finally {
      state.online.busy = false
    }
  }

  async function requestRematch() {
    var room = state.online.room
    if (!room) {
      resetOfflineBoard()
      enterOnline()
      return
    }
    if (state.online.busy) return
    state.online.busy = true
    try {
      var data = await api('/api/mini/gomoku/rooms/' + room.id + '/rematch', {
        method: 'POST',
        body: '{}'
      })
      adoptOnlineRoom(data && data.room ? data.room : null)
      if (state.online.room && state.online.room.status === 'playing') {
        toast('新对局开始')
      } else {
        toast('已请求再来一局')
      }
    } catch (err) {
      toast(err.message)
    } finally {
      state.online.busy = false
      updateStatus()
    }
  }

  async function pollOnlineOnce() {
    var room = state.online.room
    if (!room || state.online.busy || !state.online.token) return
    try {
      var data = await api('/api/mini/gomoku/rooms/' + room.id)
      var next = data && data.room
      if (!next) return
      var cur = state.online.room
      if (!cur) return
      var changed = cur.status !== next.status || cur.turn !== next.turn ||
        cur.move_count !== next.move_count || cur.winner !== next.winner ||
        cur.host_rematch !== next.host_rematch || cur.guest_rematch !== next.guest_rematch ||
        (cur.board !== next.board)
      if (changed || next.status === 'playing') {
        adoptOnlineRoom(next)
      }
    } catch (err) {
      /* 轮询失败忽略，下次重试 */
    }
  }

  function startOnlinePoll() {
    stopOnlinePoll()
    state.online.pollTimer = window.setInterval(pollOnlineOnce, 800)
  }

  function stopOnlinePoll() {
    if (state.online.pollTimer) {
      window.clearInterval(state.online.pollTimer)
      state.online.pollTimer = 0
    }
  }

  // 每秒更新倒计时，并在超时后处理
  window.setInterval(function () {
    updateTimerDisplay()
    if (state.mode === 'online') return
    if (state.over || state.aiThinking || !state.deadline) return
    if (Date.now() >= state.deadline) {
      state.over = true
      state.winner = state.current === BLACK ? WHITE : BLACK
      state.winLine = null
      state.aiSeq++
      state.aiThinking = false
      finishGame()
    }
  }, 200)

  els.modeBtn.addEventListener('click', toggleMode)
  els.undoBtn.addEventListener('click', undo)
  els.restartBtn.addEventListener('click', function () {
    if (state.mode === 'online') {
      if (state.online.room && state.online.room.status === 'finished') {
        requestRematch()
      } else {
        leaveOnlineRoom(false)
        enterOnline()
      }
      return
    }
    resetGame()
  })
  els.againBtn.addEventListener('click', function () {
    if (state.mode === 'online') {
      requestRematch()
      return
    }
    resetGame()
  })
  els.matchBtn.addEventListener('click', startMatch)
  els.joinBtn.addEventListener('click', function () {
    state.online.showJoin = !state.online.showJoin
    renderOnlinePanel()
    if (state.online.showJoin) els.joinCode.focus()
  })
  els.joinConfirm.addEventListener('click', joinRoom)
  els.leaveBtn.addEventListener('click', function () {
    leaveOnlineRoom(false)
    enterOnline()
  })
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
