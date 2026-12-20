<template>
  <div class="mini-docs">
    <header class="docs-head">
      <b>小程序接入与部署文档</b>
      <p>
        多个小程序按 <code>app_id</code> 完全独立：前台一个页面、后台一个页面；每个小程序的前台目录、接口、
        数据表和后台互不混用。
      </p>
    </header>

    <el-collapse v-model="openSections">
      <el-collapse-item title="1. 目录与资源规范（每个小程序独立）" name="layout">
        <el-table :data="layoutRows" size="small" border>
          <el-table-column prop="kind" label="资源" width="120" />
          <el-table-column prop="path" label="路径" min-width="280" />
        </el-table>
        <p class="docs-note">
          入口地址必须放在自己的 <code>/mini/&lt;app_id&gt;/</code> 目录下，服务端会校验；指向其它小程序目录会被拒绝。
          上传文件也按小程序分目录：<code>/uploads/mini/&lt;app_id&gt;/</code>。
        </p>
      </el-collapse-item>

      <el-collapse-item title="2. 新建一个小程序前台" name="front">
        <ol class="docs-list">
          <li>
            新建静态目录：<code>web/public/mini/&lt;app_id&gt;/</code>，放入
            <code>index.html</code>、<code>style.css</code>、<code>app.js</code>（纯静态，无需构建）。
          </li>
          <li>在 H5 中通过 <code>window.MM</code> 调用原生能力（浏览器打开时自行 Mock 降级）。</li>
          <li>
            登录管理后台 →「小程序前台」→「管理小程序」→ 新建：填写 app_id、名称、入口地址
            （<code>https://mm.zmvip.cn/mini/&lt;app_id&gt;/index.html</code>）、版本、可见分组与权限。
          </li>
          <li>构建并部署 Web 后，在 APP「发现」或管理端「小程序」中验证。</li>
        </ol>
      </el-collapse-item>

      <el-collapse-item title="3. 给某个小程序增加独立后台" name="backend">
        <ol class="docs-list">
          <li>
            服务端增加该小程序自己的接口：用户接口 <code>/api/mini/&lt;app_id&gt;/*</code>，
            管理接口 <code>/api/admin/mini/&lt;app_id&gt;/*</code>。
          </li>
          <li>数据表使用 <code>mini_&lt;app_id&gt;_*</code> 前缀；活动报名即 <code>mini_signup_events</code>。</li>
          <li>
            权限使用 <code>miniapps.&lt;app_id&gt;.view/edit/delete</code>，并在权限管理里登记。
          </li>
          <li>
            新增该小程序的后台页面组件，然后在
            <code>web/src/views/admin/h5Backends.ts</code> 的 <code>h5BackendModules</code> 中追加一项：
            <code>{ key, appId, name, description, component }</code>。
          </li>
          <li>
            保存后「小程序后台」页会自动出现这个后台卡片，和活动报名是同级关系；进入后只管理该小程序自己。
          </li>
        </ol>
        <p class="docs-note">
          不要把新后台塞进活动报名组件里。活动报名只是其中一个后台模块，不是总后台容器。
        </p>
      </el-collapse-item>

      <el-collapse-item title="4. JSBridge 能力" name="bridge">
        <el-table :data="bridgeRows" size="small" border>
          <el-table-column prop="api" label="API" width="130" />
          <el-table-column prop="params" label="参数" width="210" />
          <el-table-column prop="result" label="返回" min-width="240" />
        </el-table>
        <p class="docs-note">
          原生桥只注入同源页面（<code>https://mm.zmvip.cn</code>），所有调用返回 Promise。
        </p>
      </el-collapse-item>

      <el-collapse-item title="5. 构建、部署与发布" name="deploy">
        <h4>Web（含小程序前台静态文件）</h4>
        <pre>cd web
npm run typecheck
npm run build</pre>
        <p class="docs-note">
          将 <code>web/dist</code> 同步到服务器站点 Web 根目录（覆盖前先备份），并统一属主为
          <code>www:www</code>。
        </p>

        <h4>Server（有接口/数据表变更时）</h4>
        <pre>cd server
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
  go build -trimpath -ldflags "-s -w" -o bin/mm-server ./cmd/server</pre>
        <p class="docs-note">
          备份线上二进制 → 覆盖 <code>server/bin/mm-server</code> → <code>systemctl restart mm-server</code> →
          检查 <code>/api/healthz</code>。
        </p>

        <h4>发布检查</h4>
        <ul class="docs-list">
          <li>小程序前台：<code>https://mm.zmvip.cn/mini/&lt;app_id&gt;/index.html</code> 可打开。</li>
          <li>小程序后台：对应卡片可进入，且只展示该小程序的数据。</li>
          <li>APP：底部「发现」或管理端「小程序」能看到并进入。</li>
        </ul>
      </el-collapse-item>

      <el-collapse-item title="6. 常见问题" name="faq">
        <ul class="docs-list">
          <li><b>入口地址报 400：</b>入口不在自己的 <code>/mini/&lt;app_id&gt;/</code> 目录下，改成独立目录。</li>
          <li><b>打开一直刷新：</b>后台内置浏览器只对 Vue 页面做渲染校验；普通 H5 无 <code>#app</code> 时已跳过。</li>
          <li><b>小程序列表解析失败：</b><code>permissions</code> 必须按数组返回，不能是逗号字符串。</li>
          <li><b>更新后没生效：</b>提升小程序版本号，入口 URL 可加 <code>?v=</code> 参数绕过缓存。</li>
          <li><b>新增后台不显示：</b>检查是否在 <code>h5BackendModules</code> 注册，以及当前账号是否有对应权限。</li>
        </ul>
      </el-collapse-item>
    </el-collapse>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const openSections = ref(['layout'])

const layoutRows = [
  { kind: '前台源码', path: 'web/public/mini/<app_id>/' },
  { kind: '前台部署', path: 'web/dist/mini/<app_id>/' },
  { kind: '入口 URL', path: 'https://mm.zmvip.cn/mini/<app_id>/index.html' },
  { kind: '用户接口', path: '/api/mini/<app_id>/*' },
  { kind: '管理接口', path: '/api/admin/mini/<app_id>/*' },
  { kind: '数据表', path: 'mini_<app_id>_*' },
  { kind: '上传文件', path: '/uploads/mini/<app_id>/*' },
  { kind: '后台组件', path: 'web/src/views/admin/ 下每个小程序一个组件' },
  { kind: '后台注册', path: 'web/src/views/admin/h5Backends.ts' }
]

const bridgeRows = [
  { api: 'getUserInfo', params: '无', result: '{ uid, username, nickname, avatar, bio }' },
  { api: 'getToken', params: '无', result: '当前登录 token' },
  { api: 'getAppInfo', params: '无', result: '{ app_id, version }' },
  { api: 'toast', params: '{ text }', result: '{ shown: true }' },
  { api: 'storageSet', params: '{ key, value }', result: '{ saved: true }' },
  { api: 'storageGet', params: '{ key }', result: '{ value }' },
  { api: 'storageRemove', params: '{ key }', result: '{ removed: true }' },
  { api: 'openPage', params: '{ url, external? }', result: '{ opened: true }' },
  { api: 'close', params: '无', result: '关闭当前小程序容器' }
]
</script>

<style scoped>
.mini-docs {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.docs-head {
  padding: 14px 16px;
  border-radius: 14px;
  background: #eef2ff;
}

.docs-head b {
  font-size: 14px;
  color: #3730a3;
}

.docs-head p {
  margin: 5px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: #4f46e5;
}

.docs-note {
  margin: 8px 0 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: #64748b;
}

.docs-list {
  margin: 0;
  padding-left: 18px;
  font-size: 12px;
  line-height: 1.8;
  color: #475569;
}

pre {
  margin: 6px 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: #0f172a;
  color: #e2e8f0;
  font-size: 11.5px;
  line-height: 1.6;
  overflow-x: auto;
}

code {
  padding: 1px 4px;
  border-radius: 4px;
  background: #f1f5f9;
  color: #4338ca;
  font-size: 11.5px;
}

h4 {
  margin: 12px 0 4px;
  font-size: 12.5px;
  color: #0f172a;
}
</style>
