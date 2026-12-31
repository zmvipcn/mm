<template>
  <section class="push-page" v-loading="loading">
    <div class="push-hero">
      <div>
        <h3>消息推送与角标</h3>
        <p>登记各手机厂商推送参数，查看需要在厂商后台填写的信息与完整步骤。</p>
      </div>
      <div class="hero-actions">
        <el-tag :type="form.push_enabled === '1' ? 'success' : 'info'" effect="light" round>
          {{ form.push_enabled === '1' ? '总开关已启用' : '总开关未启用' }}
        </el-tag>
        <el-button v-if="can('push.edit')" type="primary" :icon="Check" :loading="saving" @click="save">保存配置</el-button>
      </div>
    </div>

    <el-alert
      type="warning"
      show-icon
      :closable="false"
      title="当前版本尚未接入厂商推送 SDK"
      description="本页可以保存各厂商参数，但只有安装了包含对应 SDK 的用户端版本后才会真正产生推送。启用开关和参数保存后立即写入服务端，客户端集成 SDK 后自动读取。"
    />

    <div class="common-grid">
      <div class="common-card">
        <div class="card-title"><el-icon><Cellphone /></el-icon> 应用基础信息</div>
        <div class="copy-row">
          <span>应用包名</span>
          <b>{{ APP_PACKAGE }}</b>
          <el-button text type="primary" :icon="CopyDocument" @click="copy(APP_PACKAGE)">复制</el-button>
        </div>
        <div class="copy-row">
          <span>应用名称</span>
          <b>MM</b>
        </div>
        <div class="copy-row signature">
          <span>签名 SHA-256</span>
          <b>{{ APP_SIGNATURE }}</b>
          <el-button text type="primary" :icon="CopyDocument" @click="copy(APP_SIGNATURE)">复制</el-button>
        </div>
        <p class="muted">厂商后台要求填写签名时，请使用正式签名证书的 SHA-256，不要填写调试签名。</p>
      </div>

      <div class="common-card">
        <div class="card-title"><el-icon><Setting /></el-icon> 全局策略</div>
        <div class="switch-row">
          <div><b>启用消息推送</b><span>总开关，关闭后所有厂商通道都不发送</span></div>
          <el-switch v-model="form.push_enabled" active-value="1" inactive-value="0" />
        </div>
        <div class="form-grid two">
          <div>
            <label class="label">角标模式</label>
            <el-select v-model="form.push_badge_mode" style="width: 100%">
              <el-option label="数字角标（推荐）" value="number" />
              <el-option label="仅红点" value="dot" />
              <el-option label="关闭角标" value="off" />
            </el-select>
          </div>
          <div>
            <label class="label">推送内容</label>
            <el-select v-model="form.push_content_mode" style="width: 100%">
              <el-option label="仅通知信号（更私密）" value="signal" />
              <el-option label="包含消息正文" value="content" />
            </el-select>
          </div>
        </div>
        <p class="muted">选择“仅通知信号”时，推送只带会话 ID，用户点开后再从 MM 服务器拉取正文，厂商平台看不到聊天内容。</p>
      </div>
    </div>

    <div class="vendor-status">
      <div v-for="v in vendors" :key="v.key" class="status-chip" :class="{ on: form[v.enabledKey] === '1' }">
        <span>{{ v.name }}</span>
        <b>{{ form[v.enabledKey] === '1' ? '已启用' : '未启用' }}</b>
      </div>
    </div>

    <el-tabs v-model="activeVendor" class="vendor-tabs">
      <el-tab-pane v-for="v in vendors" :key="v.key" :name="v.key" :label="v.name">
        <div class="vendor-head">
          <div>
            <h4>{{ v.name }}</h4>
            <p>{{ v.desc }}</p>
          </div>
          <div class="vendor-actions">
            <el-button :icon="Link" @click="openConsole(v.consoleUrl)">{{ v.consoleName }}</el-button>
            <el-switch
              v-model="form[v.enabledKey]"
              active-value="1"
              inactive-value="0"
              active-text="启用"
              inactive-text="关闭"
            />
          </div>
        </div>

        <div class="detail-grid">
          <div class="detail-card">
            <div class="card-title"><el-icon><InfoFilled /></el-icon> 填到厂商后台的信息</div>
            <div class="vendor-needs">
              <div><span>应用名称</span><b>MM</b></div>
              <div><span>应用包名</span><b>{{ APP_PACKAGE }}</b><el-button text type="primary" @click="copy(APP_PACKAGE)">复制</el-button></div>
              <div><span>签名 SHA-256</span><b class="signature-text">{{ APP_SIGNATURE }}</b><el-button text type="primary" @click="copy(APP_SIGNATURE)">复制</el-button></div>
              <div v-for="item in v.vendorNeeds" :key="item"><span>其它</span><b>{{ item }}</b></div>
            </div>
          </div>

          <div class="detail-card">
            <div class="card-title"><el-icon><Key /></el-icon> 厂商返回后填到这里</div>
            <div class="form-grid">
              <div v-for="field in v.fields" :key="field.key">
                <label class="label">{{ field.label }}<i v-if="field.required">*</i></label>
                <el-input
                  v-model="form[field.key]"
                  :type="field.secret ? 'password' : 'text'"
                  :show-password="field.secret"
                  :placeholder="field.secret ? secretPlaceholder(field.key, field.label) : field.placeholder"
                />
                <small v-if="field.hint" class="field-hint">{{ field.hint }}</small>
              </div>
            </div>
          </div>
        </div>

        <div class="steps-card">
          <div class="card-title"><el-icon><List /></el-icon> 配置步骤</div>
          <ol class="step-list">
            <li v-for="(step, index) in v.steps" :key="index">
              <span class="step-num">{{ String(index + 1).padStart(2, '0') }}</span>
              <p>{{ step }}</p>
            </li>
          </ol>
        </div>

        <div class="badge-card">
          <div class="card-title"><el-icon><Bell /></el-icon> 角标说明</div>
          <p>{{ v.badgeNote }}</p>
          <p class="muted">Android 角标没有统一标准，最终是否显示数字取决于手机桌面/ROM；不支持数字角标的桌面通常只能显示红点或不显示。</p>
        </div>

        <div v-if="v.notes?.length" class="notes-card">
          <div class="card-title"><el-icon><Warning /></el-icon> 注意事项</div>
          <ul>
            <li v-for="note in v.notes" :key="note">{{ note }}</li>
          </ul>
        </div>
      </el-tab-pane>
    </el-tabs>

    <div class="save-bar">
      <span>保存后立即写入服务端配置；厂商通道实际推送需要用户端安装包含对应 SDK 的版本。</span>
      <el-button v-if="can('push.edit')" type="primary" :icon="Check" :loading="saving" @click="save">保存全部配置</el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  Bell,
  Cellphone,
  Check,
  CopyDocument,
  InfoFilled,
  Key,
  Link,
  List,
  Setting,
  Warning
} from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import { can } from '../../utils/permission'

const APP_PACKAGE = 'cn.zmvip.mm'
const APP_SIGNATURE = '3ac2c51af2b56187bbfdfc72d0e4faedb305a944b80d85fc125d2a7ba33eba88'

const loading = ref(false)
const saving = ref(false)
const activeVendor = ref('xiaomi')
const form = reactive<Record<string, string>>({})

type PushField = {
  key: string
  label: string
  required: boolean
  secret: boolean
  placeholder: string
  hint?: string
}

type PushVendor = {
  key: string
  name: string
  desc: string
  consoleUrl: string
  consoleName: string
  enabledKey: string
  fields: PushField[]
  vendorNeeds: string[]
  steps: string[]
  badgeNote: string
  notes?: string[]
}

const vendors: PushVendor[] = [
  {
    key: 'xiaomi',
    name: '小米 Mi Push',
    desc: '小米/Redmi 设备优先走小米推送系统通道。',
    consoleUrl: 'https://dev.mi.com/platform/push',
    consoleName: '小米开放平台',
    enabledKey: 'push_xiaomi_enabled',
    fields: [
      { key: 'push_xiaomi_app_id', label: 'AppID', required: true, secret: false, placeholder: '小米后台应用 AppID' },
      { key: 'push_xiaomi_app_key', label: 'AppKey', required: true, secret: false, placeholder: '小米后台应用 AppKey' },
      { key: 'push_xiaomi_app_secret', label: 'AppSecret', required: true, secret: true, placeholder: '' }
    ],
    vendorNeeds: ['应用分类：即时通讯', '上传 MM 应用图标'],
    steps: [
      '注册并登录小米开放平台，完成开发者实名认证。',
      '创建应用：应用名称填“MM”，包名填 cn.zmvip.mm，上传应用图标。',
      '在应用信息中填写应用签名 SHA-256（使用本页上方提供的正式签名）。',
      '开通“消息推送”服务，进入推送配置页。',
      '复制 AppID、AppKey、AppSecret，填入本页并打开“启用小米通道”。',
      '保存配置后，用户端安装包含小米推送 SDK 的版本，首次启动会自动注册设备。'
    ],
    badgeNote: '小米推送可在通知参数中使用 notify_effect / notification_num 设置角标；具体数字显示取决于 MIUI 桌面版本和用户是否允许角标。',
    notes: ['小米推送有单日推送量限制，正式使用前请在后台确认额度。', '测试设备建议加入小米后台的测试设备列表。']
  },
  {
    key: 'huawei',
    name: '华为 HMS Push',
    desc: '华为设备优先走 HMS Push Kit，需安装 HMS Core。',
    consoleUrl: 'https://developer.huawei.com/consumer/cn/',
    consoleName: '华为开发者联盟',
    enabledKey: 'push_huawei_enabled',
    fields: [
      { key: 'push_huawei_app_id', label: 'AppID', required: true, secret: false, placeholder: 'AGC 项目 AppID' },
      { key: 'push_huawei_client_id', label: 'Client ID', required: true, secret: false, placeholder: 'AGC OAuth Client ID' },
      { key: 'push_huawei_client_secret', label: 'Client Secret', required: true, secret: true, placeholder: '' },
      { key: 'push_huawei_app_secret', label: 'AppSecret', required: true, secret: true, placeholder: '' },
      { key: 'push_huawei_uplink_hmac', label: '上行回调验签密钥', required: false, secret: true, placeholder: 'AGC 接收上行消息的 HMAC 密钥（选填）' },
      { key: 'push_huawei_receipt_key', label: '回执回调密钥', required: false, secret: true, placeholder: 'AGC 回执配置里的回调密钥（选填）' }
    ],
    vendorNeeds: ['应用分类：即时通讯', '在 AGC 添加 Android 应用与签名指纹'],
    steps: [
      '注册华为开发者联盟并完成实名认证。',
      '在 AppGallery Connect 创建项目，添加 Android 应用，包名填 cn.zmvip.mm。',
      '在“项目设置 → 常规”中添加应用签名 SHA-256 指纹。',
      '开通 Push Kit，下载 agconnect-services.json，放到用户端 Android 工程的 app 目录（需随版本发布）。',
      '在 AGC 项目设置获取 AppID、Client ID、Client Secret，在 Push 服务获取 AppSecret。',
      '将参数填入本页并启用华为通道；非华为设备不会使用该通道。'
    ],
    badgeNote: 'HMS Push 支持角标参数（如 badgeAddNum / badgeClass），需要在通知 payload 中按华为文档设置；桌面支持情况因机型而异。',
    notes: [
      '华为设备通常自带 HMS Core；部分荣耀新机已改用荣耀推送。',
      'agconnect-services.json 属于构建期配置，新增或更换项目后需要重新发版。',
      '如需接收上行消息，在 AGC「推送服务 → 配置 → 接收上行消息 → 接收地址」填写 https://mm.zmvip.cn/api/push/huawei/uplink，并把页面上的 HMAC 密钥填到上面的「上行回调验签密钥」。',
      '如需送达回执，在 AGC「推送服务 → 配置 → 应用回执状态 → 新建回执」的回执地址填写 https://mm.zmvip.cn/api/push/huawei/receipt。'
    ]
  },
  {
    key: 'honor',
    name: '荣耀 Push',
    desc: '荣耀新机优先走荣耀推送系统通道。',
    consoleUrl: 'https://developer.honor.com/',
    consoleName: '荣耀开发者服务平台',
    enabledKey: 'push_honor_enabled',
    fields: [
      { key: 'push_honor_app_id', label: 'AppID', required: true, secret: false, placeholder: '荣耀应用 AppID' },
      { key: 'push_honor_client_id', label: 'Client ID', required: true, secret: false, placeholder: 'OAuth Client ID' },
      { key: 'push_honor_client_secret', label: 'Client Secret', required: true, secret: true, placeholder: '' },
      { key: 'push_honor_app_secret', label: 'AppSecret', required: true, secret: true, placeholder: '' }
    ],
    vendorNeeds: ['应用分类：即时通讯', '添加 Android 包名与签名指纹'],
    steps: [
      '注册荣耀开发者服务平台并完成认证。',
      '创建应用，包名填 cn.zmvip.mm，添加正式签名 SHA-256。',
      '开通 Push Kit，下载荣耀对应的 agconnect-services.json。',
      '获取 AppID、Client ID、Client Secret、AppSecret。',
      '填入本页并启用荣耀通道，随后发布包含荣耀推送 SDK 的用户端版本。'
    ],
    badgeNote: '荣耀推送角标参数与 HMS 类似，但以荣耀推送文档为准；需桌面支持数字角标。',
    notes: ['荣耀与华为推送是两套服务，不能只配置华为通道覆盖所有荣耀新机。']
  },
  {
    key: 'oppo',
    name: 'OPPO Push',
    desc: 'OPPO/一加/realme 设备走 HeyTap 推送通道。',
    consoleUrl: 'https://open.oppomobile.com/',
    consoleName: 'OPPO 开放平台',
    enabledKey: 'push_oppo_enabled',
    fields: [
      { key: 'push_oppo_app_key', label: 'AppKey', required: true, secret: false, placeholder: 'OPPO 推送 AppKey' },
      { key: 'push_oppo_master_secret', label: 'MasterSecret', required: true, secret: true, placeholder: '' }
    ],
    vendorNeeds: ['应用分类：即时通讯', '添加包名与签名指纹'],
    steps: [
      '注册 OPPO 开放平台并完成开发者认证。',
      '创建应用，包名填 cn.zmvip.mm，上传图标并填写签名 SHA-256。',
      '开通 PUSH 服务，创建消息通道。',
      '复制 AppKey 与 MasterSecret 填入本页并启用。',
      '发布包含 OPPO 推送 SDK 的用户端版本。'
    ],
    badgeNote: 'OPPO 推送支持通知角标字段，具体显示取决于 ColorOS 桌面版本和用户设置。',
    notes: ['OPPO 对推送通道和消息分类有审核要求，正式使用前先创建并审核通道。', '一加/realme 部分机型使用 HeyTap 推送，覆盖情况需实测。']
  },
  {
    key: 'vivo',
    name: 'vivo Push',
    desc: 'vivo/iQOO 设备走 vivo 推送系统通道。',
    consoleUrl: 'https://dev.vivo.com.cn/',
    consoleName: 'vivo 开放平台',
    enabledKey: 'push_vivo_enabled',
    fields: [
      { key: 'push_vivo_app_id', label: 'AppID', required: true, secret: false, placeholder: 'vivo 推送 AppID' },
      { key: 'push_vivo_app_key', label: 'AppKey', required: true, secret: false, placeholder: 'vivo 推送 AppKey' },
      { key: 'push_vivo_app_secret', label: 'AppSecret', required: true, secret: true, placeholder: '' }
    ],
    vendorNeeds: ['应用分类：即时通讯', '添加包名与签名指纹'],
    steps: [
      '注册 vivo 开放平台并完成开发者认证。',
      '创建应用，包名填 cn.zmvip.mm，填写正式签名 SHA-256。',
      '开通推送服务，获取 AppID、AppKey、AppSecret。',
      '填入本页并启用 vivo 通道。',
      '在厂商后台登记测试设备，发布包含 vivo 推送 SDK 的用户端版本。'
    ],
    badgeNote: 'vivo 桌面角标支持情况与 OriginOS/Funtouch OS 版本有关，需在目标机型实测。',
    notes: ['vivo 推送有测试设备白名单机制，未登记设备可能收不到测试消息。']
  },
  {
    key: 'fcm',
    name: 'FCM（海外）',
    desc: '仅适用于带 Google 服务的海外 Android 设备。',
    consoleUrl: 'https://console.firebase.google.com/',
    consoleName: 'Firebase Console',
    enabledKey: 'push_fcm_enabled',
    fields: [
      { key: 'push_fcm_project_id', label: 'Firebase 项目 ID', required: true, secret: false, placeholder: 'example-project' },
      { key: 'push_fcm_service_account', label: '服务账号 JSON', required: true, secret: true, placeholder: '', hint: '粘贴 Firebase 服务账号私钥 JSON，用于服务端发送' }
    ],
    vendorNeeds: ['添加 Android 应用 cn.zmvip.mm', '添加正式签名 SHA-256'],
    steps: [
      '在 Firebase 创建项目，添加 Android 应用，包名填 cn.zmvip.mm。',
      '填写应用签名 SHA-256，下载 google-services.json 并放入用户端 app 模块（需发版）。',
      '在“项目设置 → 服务账号”生成新的私钥 JSON。',
      '将项目 ID 和服务账号 JSON 填入本页并启用 FCM 通道。',
      '仅带 Google 服务的设备可用；国内无 GMS 设备通常收不到 FCM。'
    ],
    badgeNote: 'FCM 通知可携带 notification_count 等字段，但桌面角标仍取决于启动器；iOS 由 APNs badge 控制。',
    notes: ['google-services.json 属于构建期配置，更换 Firebase 项目后需要重新发版。', '服务账号 JSON 权限很高，请只在管理员后台保存，不要提交到代码仓库。']
  }
]

const settingKeys = [
  'push_enabled',
  'push_badge_mode',
  'push_content_mode',
  ...vendors.flatMap((v) => [v.enabledKey, ...v.fields.map((f) => f.key)])
]

function secretPlaceholder(key: string, label: string) {
  return form[`${key}_set`] === '1' ? `${label} 已配置，留空不修改` : `填写 ${label}`
}

function copy(text: string) {
  navigator.clipboard?.writeText(text).then(
    () => ElMessage.success('已复制'),
    () => ElMessage.warning('复制失败，请手动选择复制')
  )
}

function openConsole(url: string) {
  window.open(url, '_blank', 'noopener')
}

async function load() {
  loading.value = true
  try {
    const data = await adminApi.pushSettings()
    Object.keys(data).forEach((key) => {
      form[key] = data[key] ?? ''
    })
    settingKeys.forEach((key) => {
      if (form[key] === undefined) form[key] = ''
    })
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    const payload: Record<string, string> = {}
    settingKeys.forEach((key) => {
      payload[key] = form[key] ?? ''
    })
    const data = await adminApi.savePushSettings(payload)
    Object.keys(data).forEach((key) => {
      form[key] = data[key] ?? ''
    })
    ElMessage.success('推送配置已保存')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.push-page { display: flex; flex-direction: column; gap: 14px; }
.push-hero {
  display: flex; align-items: flex-start; justify-content: space-between; gap: 16px;
  padding: 20px 22px; border-radius: 20px; color: #fff;
  background: linear-gradient(135deg, #4f46e5, #7c3aed 60%, #a855f7);
}
.push-hero h3 { margin: 0; font-size: 20px; }
.push-hero p { margin: 6px 0 0; font-size: 12px; color: rgba(255,255,255,.82); }
.hero-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.common-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 14px; }
.common-card, .detail-card, .steps-card, .badge-card, .notes-card {
  background: #fff; border: 1px solid #edf0f5; border-radius: 18px; padding: 16px 18px;
}
.card-title { display: flex; align-items: center; gap: 7px; font-size: 14px; font-weight: 700; color: #334155; margin-bottom: 12px; }
.card-title .el-icon { color: #4f46e5; }
.copy-row { display: flex; align-items: center; gap: 10px; padding: 8px 0; border-bottom: 1px dashed #eef1f6; font-size: 12px; }
.copy-row:last-of-type { border-bottom: 0; }
.copy-row span { width: 86px; color: #64748b; flex: none; }
.copy-row b { flex: 1; min-width: 0; color: #0f172a; font-weight: 600; overflow-wrap: anywhere; }
.copy-row.signature b { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11px; }
.muted { margin: 8px 0 0; color: #94a3b8; font-size: 11.5px; line-height: 1.7; }
.switch-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 8px 0 12px; }
.switch-row b { display: block; font-size: 13px; color: #1e293b; }
.switch-row span { display: block; margin-top: 3px; color: #94a3b8; font-size: 11px; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.form-grid.two { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.label { display: block; margin: 0 0 6px; color: #475569; font-size: 12px; font-weight: 600; }
.label i { color: #ef4444; font-style: normal; margin-left: 2px; }
.field-hint { display: block; margin-top: 4px; color: #94a3b8; font-size: 10.5px; line-height: 1.5; }
.vendor-status { display: flex; flex-wrap: wrap; gap: 8px; }
.status-chip { display: flex; align-items: center; gap: 7px; padding: 6px 11px; border-radius: 999px; background: #f1f5f9; color: #64748b; font-size: 11.5px; }
.status-chip b { color: #94a3b8; font-size: 11px; }
.status-chip.on { background: #ecfdf5; color: #047857; }
.status-chip.on b { color: #059669; }
.vendor-tabs :deep(.el-tabs__header) { margin-bottom: 12px; }
.vendor-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 14px; }
.vendor-head h4 { margin: 0; font-size: 17px; color: #0f172a; }
.vendor-head p { margin: 5px 0 0; color: #94a3b8; font-size: 12px; }
.vendor-actions { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }
.detail-grid { display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr); gap: 14px; margin-bottom: 14px; }
.vendor-needs { display: flex; flex-direction: column; }
.vendor-needs > div { display: flex; align-items: flex-start; gap: 10px; padding: 8px 0; border-bottom: 1px dashed #eef1f6; font-size: 12px; }
.vendor-needs > div:last-child { border-bottom: 0; }
.vendor-needs span { width: 82px; flex: none; color: #64748b; }
.vendor-needs b { flex: 1; min-width: 0; color: #1e293b; font-weight: 600; overflow-wrap: anywhere; }
.signature-text { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 10.5px; }
.step-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 10px; }
.step-list li { display: flex; align-items: flex-start; gap: 10px; }
.step-num { flex: none; width: 26px; height: 26px; border-radius: 9px; background: #eef2ff; color: #4f46e5; font-size: 11px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.step-list p { margin: 2px 0 0; color: #475569; font-size: 12.5px; line-height: 1.65; }
.badge-card, .notes-card { margin-top: 14px; }
.badge-card p { margin: 0; color: #475569; font-size: 12.5px; line-height: 1.75; }
.notes-card ul { margin: 0; padding-left: 18px; color: #475569; font-size: 12.5px; line-height: 1.8; }
.save-bar { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 14px 18px; background: #fff; border: 1px solid #edf0f5; border-radius: 16px; }
.save-bar span { color: #94a3b8; font-size: 11.5px; }
:deep(.el-alert) { border-radius: 14px; }
@media (max-width: 1000px) {
  .common-grid, .detail-grid { grid-template-columns: minmax(0, 1fr); }
  .push-hero, .save-bar { flex-direction: column; align-items: stretch; }
}
@media (max-width: 680px) {
  .form-grid, .form-grid.two { grid-template-columns: minmax(0, 1fr); }
  .vendor-head { flex-direction: column; }
}
</style>
