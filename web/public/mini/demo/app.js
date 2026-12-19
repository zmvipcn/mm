(function () {
  "use strict";

  var ORIGIN = "https://mm.zmvip.cn";
  var logEl = document.getElementById("log");
  var badgeEl = document.getElementById("bridge-badge");
  var bodyEl = document.body;

  function log(text) {
    var time = new Date().toLocaleTimeString("zh-CN", { hour12: false });
    logEl.textContent = "[" + time + "] " + text + "\n" + logEl.textContent;
  }

  function resolveUrl(url) {
    if (!url) return "";
    if (/^https?:\/\//i.test(url)) return url;
    return ORIGIN + (url.charAt(0) === "/" ? url : "/" + url);
  }

  function setText(id, text) {
    var el = document.getElementById(id);
    if (el) el.textContent = text;
  }

  // ---------- 原生桥 ----------
  var bridgeReady = false;
  var seq = 0;
  var pending = {};

  function deliver(payload) {
    var msg = typeof payload === "string" ? safeParse(payload) : payload;
    if (!msg || !msg.id) return;
    var p = pending[msg.id];
    if (!p) return;
    delete pending[msg.id];
    if (msg.ok) {
      p.resolve(msg.data);
    } else {
      p.reject(new Error(msg.message || "原生调用失败"));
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

  // ---------- 浏览器预览 Mock ----------
  function mockStorageKey(key) {
    return "mm_mini_demo_" + key;
  }

  var mockUser = {
    uid: 1001,
    username: "demo",
    nickname: "演示用户",
    avatar: "",
    bio: "浏览器预览模式"
  };

  var mock = {
    getUserInfo: function () {
      return Promise.resolve(mockUser);
    },
    getToken: function () {
      return Promise.resolve("");
    },
    getAppInfo: function () {
      return Promise.resolve({ app_id: "demo", version: "1.0.0-preview" });
    },
    toast: function (params) {
      var tip = document.createElement("div");
      tip.textContent = (params && params.text) || "提示";
      tip.style.cssText =
        "position:fixed;left:50%;bottom:44px;transform:translateX(-50%);" +
        "background:rgba(17,24,39,.9);color:#fff;padding:9px 16px;border-radius:999px;" +
        "font-size:12px;z-index:99;max-width:80%;text-align:center";
      bodyEl.appendChild(tip);
      setTimeout(function () {
        tip.remove();
      }, 1600);
      return Promise.resolve({ shown: true, mock: true });
    },
    storageSet: function (params) {
      localStorage.setItem(mockStorageKey(params.key), String(params.value));
      return Promise.resolve({ saved: true });
    },
    storageGet: function (params) {
      return Promise.resolve({ value: localStorage.getItem(mockStorageKey(params.key)) });
    },
    storageRemove: function (params) {
      localStorage.removeItem(mockStorageKey(params.key));
      return Promise.resolve({ removed: true });
    },
    openPage: function (params) {
      if (params && params.url) window.open(params.url, "_blank");
      return Promise.resolve({ opened: true, mock: true });
    },
    close: function () {
      if (history.length > 1) history.back();
      return Promise.resolve({ closed: false, mock: true });
    }
  };

  function call(api, params) {
    log("调用 " + api + " " + JSON.stringify(params || {}));
    var runner = bridgeReady ? invoke(api, params) : (mock[api] ? mock[api](params) : Promise.reject(new Error("Mock 不支持 " + api)));
    return runner.then(
      function (data) {
        log("回调 " + api + " → " + JSON.stringify(data));
        return data;
      },
      function (err) {
        log("错误 " + api + " → " + err.message);
        throw err;
      }
    );
  }

  // ---------- 页面逻辑 ----------
  function renderUser(user) {
    if (!user) return;
    setText("user-name", user.nickname || user.username || "用户");
    setText("user-sub", "@" + (user.username || "-") + " · UID " + (user.uid || "-"));
    var avatar = resolveUrl(user.avatar);
    var avatarEl = document.getElementById("avatar");
    if (avatar) {
      avatarEl.style.backgroundImage = "url('" + avatar + "')";
      avatarEl.textContent = "";
    } else {
      avatarEl.style.backgroundImage = "";
      avatarEl.textContent = String(user.nickname || user.username || "M").slice(0, 1);
    }
  }

  async function loadUser() {
    try {
      var user = await call("getUserInfo");
      renderUser(user);
    } catch (e) {
      /* ignore */
    }
  }

  async function loadAppInfo() {
    try {
      var info = await call("getAppInfo");
      setText("app-info", "小程序版本：" + (info.version || "-") + " · app_id：" + (info.app_id || "demo"));
    } catch (e) {
      /* ignore */
    }
  }

  async function requestMe() {
    try {
      var token = await call("getToken");
      if (!token) {
        log("未获取到登录态，浏览器预览模式无法请求 /auth/me");
        return;
      }
      var resp = await fetch(ORIGIN + "/api/auth/me", {
        headers: { Authorization: "Bearer " + token }
      });
      var body = await resp.json();
      log("GET /api/auth/me → HTTP " + resp.status + " " + JSON.stringify(body));
      if (body && body.data && body.data.user) {
        renderUser(body.data.user);
      }
    } catch (e) {
      log("请求 /auth/me 失败：" + e.message);
    }
  }

  document.addEventListener("click", async function (event) {
    var target = event.target.closest("[data-action]");
    if (!target) return;
    var action = target.getAttribute("data-action");
    try {
      if (action === "user") {
        var user = await call("getUserInfo");
        renderUser(user);
      } else if (action === "me") {
        await requestMe();
      } else if (action === "toast") {
        await call("toast", { text: "来自 H5 小程序的原生提示" });
      } else if (action === "open") {
        await call("openPage", { url: ORIGIN + "/", external: true });
      } else if (action === "close") {
        await call("close");
      } else if (action === "save") {
        var note = document.getElementById("note").value || "hello mm";
        await call("storageSet", { key: "demo_note", value: note });
      } else if (action === "load") {
        var value = await call("storageGet", { key: "demo_note" });
        log("本地存储读取 → " + JSON.stringify(value));
      }
    } catch (e) {
      /* 已记录日志 */
    }
  });

  function boot() {
    if (tryBind()) {
      badgeEl.textContent = "原生桥已连接";
      badgeEl.className = "badge ok";
    } else {
      var timer = setInterval(function () {
        if (tryBind()) {
          clearInterval(timer);
          badgeEl.textContent = "原生桥已连接";
          badgeEl.className = "badge ok";
          loadAppInfo();
          loadUser();
        }
      }, 120);
      setTimeout(function () {
        clearInterval(timer);
        if (!bridgeReady) {
          badgeEl.textContent = "浏览器预览模式";
          badgeEl.className = "badge mock";
          log("未检测到 MMChannel，已启用浏览器 Mock。");
          loadAppInfo();
          loadUser();
        }
      }, 1200);
      return;
    }
    log("检测到原生桥，开始加载用户信息。");
    loadAppInfo();
    loadUser();
  }

  boot();
})();
