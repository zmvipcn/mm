(function () {
  "use strict";

  var bridgeReady = false;
  var seq = 0;
  var pending = {};
  var state = {
    token: "",
    user: null,
    events: [],
    my: [],
    mock: false
  };
  var pendingEventId = 0;
  var toastTimer = 0;

  var els = {
    badge: document.getElementById("bridge-badge"),
    events: document.getElementById("events"),
    emptyEvents: document.getElementById("empty-events"),
    my: document.getElementById("my"),
    emptyMy: document.getElementById("empty-my"),
    myCount: document.getElementById("my-count"),
    sheet: document.getElementById("sheet"),
    sheetTitle: document.getElementById("sheet-title"),
    sheetSub: document.getElementById("sheet-sub"),
    name: document.getElementById("f-name"),
    phone: document.getElementById("f-phone"),
    remark: document.getElementById("f-remark"),
    submit: document.getElementById("sheet-submit"),
    sheetCancel: document.getElementById("sheet-cancel"),
    toast: document.getElementById("toast"),
    refresh: document.getElementById("refresh")
  };

  function esc(value) {
    return String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function fmtTime(iso) {
    if (!iso) return "时间待定";
    var date = new Date(iso);
    if (isNaN(date.getTime())) return "时间待定";
    var mm = String(date.getMonth() + 1).padStart(2, "0");
    var dd = String(date.getDate()).padStart(2, "0");
    var hh = String(date.getHours()).padStart(2, "0");
    var mi = String(date.getMinutes()).padStart(2, "0");
    return mm + "月" + dd + "日 " + hh + ":" + mi;
  }

  function showToast(text) {
    els.toast.textContent = text;
    els.toast.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () {
      els.toast.hidden = true;
    }, 1800);
  }

  function nativeToast(text) {
    if (bridgeReady) {
      invoke("toast", { text: text }).catch(function () {
        showToast(text);
      });
    } else {
      showToast(text);
    }
  }

  // ---------- 原生桥 ----------
  function deliver(payload) {
    var msg = typeof payload === "string" ? safeParse(payload) : payload;
    if (!msg || !msg.id) return;
    var task = pending[msg.id];
    if (!task) return;
    delete pending[msg.id];
    if (msg.ok) {
      task.resolve(msg.data);
    } else {
      task.reject(new Error(msg.message || "原生调用失败"));
    }
  }

  function safeParse(text) {
    try {
      return JSON.parse(text);
    } catch (e) {
      return null;
    }
  }

  function tryBind() {
    if (!window.MMChannel) return false;
    window.MMChannel.onmessage = function (event) {
      deliver(event.data);
    };
    bridgeReady = true;
    return true;
  }

  function invoke(api, params) {
    return new Promise(function (resolve, reject) {
      if (!bridgeReady || !window.MMChannel) {
        reject(new Error("当前环境无原生桥"));
        return;
      }
      var id = ++seq;
      pending[id] = { resolve: resolve, reject: reject };
      window.MMChannel.postMessage(
        JSON.stringify({ id: id, api: api, params: params || {} })
      );
      setTimeout(function () {
        if (pending[id]) {
          delete pending[id];
          reject(new Error("原生调用超时: " + api));
        }
      }, 12000);
    });
  }

  function detectBridge() {
    return new Promise(function (resolve) {
      if (tryBind()) {
        resolve(true);
        return;
      }
      var timer = setInterval(function () {
        if (tryBind()) {
          clearInterval(timer);
          resolve(true);
        }
      }, 100);
      setTimeout(function () {
        clearInterval(timer);
        resolve(bridgeReady);
      }, 1200);
    });
  }

  // ---------- 后端接口 ----------
  async function api(path, options) {
    var opts = options || {};
    var headers = Object.assign({}, opts.headers || {});
    if (state.token) headers.Authorization = "Bearer " + state.token;
    if (opts.body) headers["Content-Type"] = "application/json";
    var resp = await fetch(path, {
      method: opts.method || "GET",
      headers: headers,
      body: opts.body
    });
    var body = await resp.json().catch(function () {
      return null;
    });
    if (!resp.ok || (body && body.code !== 0)) {
      throw new Error((body && body.message) || "请求失败 HTTP " + resp.status);
    }
    return body ? body.data : null;
  }

  async function refresh() {
    if (state.mock) {
      loadMock();
      render();
      return;
    }
    try {
      var events = await api("/api/mini/signup/events");
      var mine = await api("/api/mini/signup/my");
      state.events = (events && events.list) || [];
      state.my = (mine && mine.list) || [];
      render();
    } catch (e) {
      showToast(e.message);
    }
  }

  // ---------- 浏览器演示数据 ----------
  function mockEvents() {
    var start = new Date(Date.now() + 7 * 24 * 3600 * 1000);
    var end = new Date(start.getTime() + 2 * 3600 * 1000);
    return [
      {
        id: 1,
        title: "示例活动：产品交流会",
        description: "介绍 MM 最新能力与 H5 小程序接入方式，欢迎报名参加。（浏览器演示数据）",
        location: "线上会议室",
        start_at: start.toISOString(),
        end_at: end.toISOString(),
        capacity: 50,
        status: "published",
        registered: 0,
        mine: false
      }
    ];
  }

  function loadMock() {
    var events = mockEvents();
    var mine = [];
    try {
      mine = JSON.parse(localStorage.getItem("mm_signup_mock_my") || "[]");
    } catch (e) {
      mine = [];
    }
    events.forEach(function (event) {
      var hit = mine.filter(function (item) {
        return item.event_id === event.id;
      }).length;
      event.registered = hit;
      event.mine = hit > 0;
    });
    state.events = events;
    state.my = mine;
  }

  function saveMockMine(mine) {
    localStorage.setItem("mm_signup_mock_my", JSON.stringify(mine));
  }

  // ---------- 渲染 ----------
  function eventTag(event) {
    if (event.status === "closed") return '<span class="tag closed">已结束</span>';
    if (event.capacity > 0 && event.registered >= event.capacity) {
      return '<span class="tag full">名额已满</span>';
    }
    return '<span class="tag">报名中</span>';
  }

  function render() {
    els.events.innerHTML = state.events
      .map(function (event) {
        var full = event.capacity > 0 && event.registered >= event.capacity;
        var actions = "";
        if (event.mine) {
          actions =
            '<span class="done">已报名</span>' +
            '<button class="btn danger" type="button" data-cancel="' +
            event.id +
            '">取消报名</button>';
        } else {
          actions =
            '<button class="btn primary" type="button" data-register="' +
            event.id +
            '"' +
            (full || event.status !== "published" ? " disabled" : "") +
            ">" +
            (full ? "名额已满" : "立即报名") +
            "</button>";
        }
        return (
          '<article class="event">' +
          '<div class="event-top"><h3>' +
          esc(event.title) +
          "</h3>" +
          eventTag(event) +
          "</div>" +
          (event.description ? '<p class="desc">' + esc(event.description) + "</p>" : "") +
          '<div class="meta">' +
          "<span>时间：" +
          esc(fmtTime(event.start_at)) +
          "</span>" +
          "<span>地点：" +
          esc(event.location || "待定") +
          "</span>" +
          "<span>名额：" +
          (event.capacity > 0 ? event.registered + "/" + event.capacity : event.registered + " 人") +
          "</span>" +
          "</div>" +
          '<div class="event-actions">' +
          actions +
          "</div>" +
          "</article>"
        );
      })
      .join("");
    els.emptyEvents.hidden = state.events.length > 0;

    els.my.innerHTML = state.my
      .map(function (item) {
        return (
          '<div class="my-item">' +
          '<div class="my-main">' +
          "<b>" +
          esc(item.title) +
          "</b>" +
          "<span>" +
          esc(fmtTime(item.start_at)) +
          " · " +
          esc(item.location || "地点待定") +
          "</span>" +
          "<span>报名人：" +
          esc(item.name) +
          " · " +
          esc(item.phone) +
          "</span>" +
          "</div>" +
          '<button class="btn danger" type="button" data-mycancel="' +
          item.event_id +
          '">取消</button>' +
          "</div>"
        );
      })
      .join("");
    els.emptyMy.hidden = state.my.length > 0;
    els.myCount.textContent = state.my.length + " 条";
  }

  // ---------- 交互 ----------
  function findEvent(id) {
    for (var i = 0; i < state.events.length; i++) {
      if (state.events[i].id === id) return state.events[i];
    }
    return null;
  }

  function openSheet(eventId) {
    var event = findEvent(eventId);
    if (!event) return;
    pendingEventId = eventId;
    els.sheetTitle.textContent = "报名：" + event.title;
    els.sheetSub.textContent = fmtTime(event.start_at) + " · " + (event.location || "地点待定");
    var user = state.user || {};
    els.name.value = user.nickname || user.username || "";
    els.phone.value = "";
    els.remark.value = "";
    els.sheet.hidden = false;
  }

  function closeSheet() {
    els.sheet.hidden = true;
    pendingEventId = 0;
  }

  async function submitRegister() {
    var event = findEvent(pendingEventId);
    if (!event) return;
    var name = els.name.value.trim();
    var phone = els.phone.value.trim();
    var remark = els.remark.value.trim();
    if (!name || !phone) {
      nativeToast("请填写姓名和手机号");
      return;
    }
    els.submit.disabled = true;
    try {
      if (state.mock) {
        var mine = state.my.slice();
        mine = mine.filter(function (item) {
          return item.event_id !== event.id;
        });
        mine.unshift({
          id: Date.now(),
          event_id: event.id,
          title: event.title,
          location: event.location,
          start_at: event.start_at,
          end_at: event.end_at,
          name: name,
          phone: phone,
          remark: remark,
          created_at: new Date().toISOString()
        });
        saveMockMine(mine);
        loadMock();
        render();
      } else {
        await api("/api/mini/signup/events/" + event.id + "/register", {
          method: "POST",
          body: JSON.stringify({ name: name, phone: phone, remark: remark })
        });
        closeSheet();
        await refresh();
      }
      closeSheet();
      nativeToast("报名成功");
    } catch (e) {
      nativeToast(e.message || "报名失败");
    } finally {
      els.submit.disabled = false;
    }
  }

  async function cancel(eventId) {
    try {
      if (state.mock) {
        var mine = state.my.filter(function (item) {
          return item.event_id !== eventId;
        });
        saveMockMine(mine);
        loadMock();
        render();
      } else {
        await api("/api/mini/signup/events/" + eventId + "/cancel", { method: "POST" });
        await refresh();
      }
      nativeToast("已取消报名");
    } catch (e) {
      nativeToast(e.message || "取消失败");
    }
  }

  document.addEventListener("click", function (event) {
    var target = event.target.closest("button");
    if (!target) return;
    if (target.hasAttribute("data-register")) {
      openSheet(Number(target.getAttribute("data-register")));
    } else if (target.hasAttribute("data-cancel")) {
      cancel(Number(target.getAttribute("data-cancel")));
    } else if (target.hasAttribute("data-mycancel")) {
      cancel(Number(target.getAttribute("data-mycancel")));
    }
  });

  els.submit.addEventListener("click", submitRegister);
  els.sheetCancel.addEventListener("click", closeSheet);
  els.sheet.addEventListener("click", function (event) {
    if (event.target === els.sheet) closeSheet();
  });
  els.refresh.addEventListener("click", function () {
    refresh();
    nativeToast("已刷新");
  });

  async function boot() {
    var ok = await detectBridge();
    if (ok) {
      els.badge.textContent = "原生桥已连接";
      els.badge.className = "badge ok";
      try {
        state.token = await invoke("getToken");
      } catch (e) {
        state.token = "";
      }
      try {
        state.user = await invoke("getUserInfo");
      } catch (e) {
        state.user = null;
      }
    }

    if (!state.token) {
      try {
        state.token = localStorage.getItem("mm_token") || "";
      } catch (e) {
        state.token = "";
      }
    }
    if (!state.user) {
      try {
        state.user = JSON.parse(localStorage.getItem("mm_user") || "null");
      } catch (e) {
        state.user = null;
      }
    }

    if (!state.token) {
      state.mock = true;
      els.badge.textContent = ok ? "未登录演示模式" : "浏览器演示模式";
      els.badge.className = "badge mock";
      loadMock();
      render();
      return;
    }

    if (!ok) {
      els.badge.textContent = "网页登录模式";
      els.badge.className = "badge ok";
    }

    await refresh();
  }

  boot();
})();
