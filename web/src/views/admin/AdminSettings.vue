<template>
  <section class="settings-card" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>系统配置</h3>
        <p>站点信息、注册与反馈开关，保存后立即生效</p>
      </div>
      <el-button v-if="can('settings.edit')" type="primary" :icon="Check" :loading="saving" @click="save">保存配置</el-button>
    </div>

    <div class="section">
      <div class="section-title">站点信息</div>
      <div class="form-grid">
        <div>
          <label class="label">站点名称</label>
          <el-input v-model="form.site_name" maxlength="40" />
        </div>
        <div>
          <label class="label">支持邮箱</label>
          <el-input v-model="form.support_email" maxlength="128" placeholder="选填" />
        </div>
      </div>
      <label class="label">站点描述</label>
      <el-input v-model="form.site_description" maxlength="120" />
      <label class="label">公告</label>
      <el-input
        v-model="form.announcement"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
        placeholder="登录页或客户端展示的公告内容"
      />
    </div>

    <div class="section">
      <div class="section-title">功能开关</div>
      <div class="switch-row">
        <div>
          <b>开放注册</b>
          <span>关闭后新用户无法注册，管理员仍可手动创建账号</span>
        </div>
        <el-switch v-model="form.register_enabled" />
      </div>
      <div class="switch-row">
        <div>
          <b>允许意见反馈</b>
          <span>关闭后客户端「帮助与反馈」将不能提交新反馈</span>
        </div>
        <el-switch v-model="form.feedback_enabled" />
      </div>
    </div>

    <div class="section">
      <div class="section-title">邮箱服务</div>
      <div class="switch-row">
        <div>
          <b>启用邮件发送</b>
          <span>用于发送验证码、通知邮件，可在下方测试发送</span>
        </div>
        <el-switch v-model="form.smtp_enabled" />
      </div>
      <div class="form-grid">
        <div>
          <label class="label">SMTP 服务器</label>
          <el-input v-model="form.smtp_host" placeholder="smtp.example.com" />
        </div>
        <div>
          <label class="label">SMTP 端口</label>
          <el-input v-model="form.smtp_port" placeholder="465" />
        </div>
        <div>
          <label class="label">加密方式</label>
          <el-select v-model="form.smtp_secure" style="width: 100%">
            <el-option label="SSL" value="ssl" />
            <el-option label="STARTTLS" value="starttls" />
            <el-option label="不加密" value="none" />
          </el-select>
        </div>
        <div>
          <label class="label">发件账号</label>
          <el-input v-model="form.smtp_username" placeholder="no-reply@example.com" />
        </div>
        <div>
          <label class="label">SMTP 密码 / 授权码</label>
          <el-input
            v-model="form.smtp_password"
            type="password"
            show-password
            :placeholder="secretPlaceholder('smtp_password_set', '留空不修改')"
          />
        </div>
        <div>
          <label class="label">发件邮箱</label>
          <el-input v-model="form.smtp_from" placeholder="no-reply@example.com" />
        </div>
        <div>
          <label class="label">发件人名称</label>
          <el-input v-model="form.smtp_from_name" placeholder="MM" />
        </div>
      </div>
      <div class="test-row">
        <el-input v-model="testTo" placeholder="收件邮箱" style="max-width: 260px" />
        <el-button v-if="can('settings.test_email')" :loading="testingEmail" @click="sendTestEmail">发送测试邮件</el-button>
        <span class="test-tip">先保存配置再测试</span>
      </div>
    </div>

    <div class="section">
      <div class="section-title">短信服务</div>
      <div class="switch-row">
        <div>
          <b>启用短信发送</b>
          <span>用于发送验证码短信，可在下方测试发送</span>
        </div>
        <el-switch v-model="form.sms_enabled" />
      </div>
      <label class="label">短信服务商</label>
      <el-select v-model="form.sms_provider" style="width: 220px">
        <el-option label="阿里云短信" value="aliyun" />
        <el-option label="腾讯云短信" value="tencent" />
      </el-select>
      <div v-if="form.sms_provider === 'aliyun'">
        <div class="form-grid">
          <div>
            <label class="label">AccessKey ID</label>
            <el-input v-model="form.aliyun_access_key_id" />
          </div>
          <div>
            <label class="label">AccessKey Secret</label>
            <el-input
              v-model="form.aliyun_access_key_secret"
              type="password"
              show-password
              :placeholder="secretPlaceholder('aliyun_access_key_secret_set', '留空不修改')"
            />
          </div>
          <div>
            <label class="label">短信签名</label>
            <el-input v-model="form.aliyun_sign_name" />
          </div>
          <div>
            <label class="label">模板 CODE</label>
            <el-input v-model="form.aliyun_template_code" />
          </div>
        </div>
      </div>
      <div v-else>
        <div class="form-grid">
          <div>
            <label class="label">SecretId</label>
            <el-input v-model="form.tencent_secret_id" />
          </div>
          <div>
            <label class="label">SecretKey</label>
            <el-input
              v-model="form.tencent_secret_key"
              type="password"
              show-password
              :placeholder="secretPlaceholder('tencent_secret_key_set', '留空不修改')"
            />
          </div>
          <div>
            <label class="label">SDK AppID</label>
            <el-input v-model="form.tencent_sdk_app_id" />
          </div>
          <div>
            <label class="label">短信签名</label>
            <el-input v-model="form.tencent_sign_name" />
          </div>
          <div>
            <label class="label">模板 ID</label>
            <el-input v-model="form.tencent_template_id" />
          </div>
        </div>
      </div>
      <div class="test-row">
        <el-input v-model="testPhone" placeholder="手机号" style="max-width: 220px" />
        <el-button v-if="can('settings.test_sms')" :loading="testingSms" @click="sendTestSms">发送测试短信</el-button>
        <span class="test-tip">先保存配置再测试</span>
      </div>
    </div>

    <div class="section">
      <div class="section-title">下载提示</div>
      <label class="label">APP 下载页提示</label>
      <el-input
        v-model="form.app_download_note"
        type="textarea"
        :rows="3"
        maxlength="500"
        show-word-limit
      />
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Check } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import { can } from '../../utils/permission'

const loading = ref(false)
const saving = ref(false)
const form = reactive({
  site_name: 'MM',
  site_description: '跨平台即时通讯',
  announcement: '',
  support_email: '',
  register_enabled: true,
  feedback_enabled: true,
  app_download_note: '',
  smtp_enabled: false,
  smtp_host: '',
  smtp_port: '465',
  smtp_username: '',
  smtp_password: '',
  smtp_secure: 'ssl',
  smtp_from: '',
  smtp_from_name: 'MM',
  sms_enabled: false,
  sms_provider: 'aliyun',
  aliyun_access_key_id: '',
  aliyun_access_key_secret: '',
  aliyun_sign_name: '',
  aliyun_template_code: '',
  tencent_secret_id: '',
  tencent_secret_key: '',
  tencent_sdk_app_id: '',
  tencent_sign_name: '',
  tencent_template_id: ''
})
const secretsSet = reactive<Record<string, string>>({})
const testTo = ref('')
const testPhone = ref('')
const testingEmail = ref(false)
const testingSms = ref(false)

function secretPlaceholder(key: string, fallback: string) {
  return secretsSet[key] === '1' ? `已设置，${fallback}` : fallback
}

async function load() {
  loading.value = true
  try {
    const data = await adminApi.settings()
    form.site_name = data.site_name || 'MM'
    form.site_description = data.site_description || ''
    form.announcement = data.announcement || ''
    form.support_email = data.support_email || ''
    form.register_enabled = data.register_enabled !== '0'
    form.feedback_enabled = data.feedback_enabled !== '0'
    form.app_download_note = data.app_download_note || ''
    form.smtp_enabled = data.smtp_enabled === '1'
    form.smtp_host = data.smtp_host || ''
    form.smtp_port = data.smtp_port || '465'
    form.smtp_username = data.smtp_username || ''
    form.smtp_secure = data.smtp_secure || 'ssl'
    form.smtp_from = data.smtp_from || ''
    form.smtp_from_name = data.smtp_from_name || 'MM'
    form.smtp_password = ''
    form.sms_enabled = data.sms_enabled === '1'
    form.sms_provider = data.sms_provider || 'aliyun'
    form.aliyun_access_key_id = data.aliyun_access_key_id || ''
    form.aliyun_sign_name = data.aliyun_sign_name || ''
    form.aliyun_template_code = data.aliyun_template_code || ''
    form.tencent_secret_id = data.tencent_secret_id || ''
    form.tencent_sdk_app_id = data.tencent_sdk_app_id || ''
    form.tencent_sign_name = data.tencent_sign_name || ''
    form.tencent_template_id = data.tencent_template_id || ''
    form.aliyun_access_key_secret = ''
    form.tencent_secret_key = ''
    secretsSet.smtp_password_set = data.smtp_password_set || '0'
    secretsSet.aliyun_access_key_secret_set = data.aliyun_access_key_secret_set || '0'
    secretsSet.tencent_secret_key_set = data.tencent_secret_key_set || '0'
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.site_name.trim()) {
    ElMessage.warning('站点名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload: Record<string, string> = {
      site_name: form.site_name.trim(),
      site_description: form.site_description.trim(),
      announcement: form.announcement.trim(),
      support_email: form.support_email.trim(),
      register_enabled: form.register_enabled ? '1' : '0',
      feedback_enabled: form.feedback_enabled ? '1' : '0',
      app_download_note: form.app_download_note.trim(),
      smtp_enabled: form.smtp_enabled ? '1' : '0',
      smtp_host: form.smtp_host.trim(),
      smtp_port: form.smtp_port.trim(),
      smtp_username: form.smtp_username.trim(),
      smtp_secure: form.smtp_secure,
      smtp_from: form.smtp_from.trim(),
      smtp_from_name: form.smtp_from_name.trim(),
      sms_enabled: form.sms_enabled ? '1' : '0',
      sms_provider: form.sms_provider,
      aliyun_access_key_id: form.aliyun_access_key_id.trim(),
      aliyun_sign_name: form.aliyun_sign_name.trim(),
      aliyun_template_code: form.aliyun_template_code.trim(),
      tencent_secret_id: form.tencent_secret_id.trim(),
      tencent_sdk_app_id: form.tencent_sdk_app_id.trim(),
      tencent_sign_name: form.tencent_sign_name.trim(),
      tencent_template_id: form.tencent_template_id.trim()
    }
    if (form.smtp_password) payload.smtp_password = form.smtp_password
    if (form.aliyun_access_key_secret) payload.aliyun_access_key_secret = form.aliyun_access_key_secret
    if (form.tencent_secret_key) payload.tencent_secret_key = form.tencent_secret_key
    const data = await adminApi.saveSettings(payload)
    form.smtp_password = ''
    form.aliyun_access_key_secret = ''
    form.tencent_secret_key = ''
    secretsSet.smtp_password_set = data.smtp_password_set || '0'
    secretsSet.aliyun_access_key_secret_set = data.aliyun_access_key_secret_set || '0'
    secretsSet.tencent_secret_key_set = data.tencent_secret_key_set || '0'
    ElMessage.success('配置已保存')
  } finally {
    saving.value = false
  }
}

async function sendTestEmail() {
  if (!testTo.value.trim()) {
    ElMessage.warning('请填写收件邮箱')
    return
  }
  testingEmail.value = true
  try {
    await adminApi.testEmail(testTo.value.trim())
    ElMessage.success('测试邮件已发送，请检查收件箱')
  } finally {
    testingEmail.value = false
  }
}

async function sendTestSms() {
  if (!testPhone.value.trim()) {
    ElMessage.warning('请填写手机号')
    return
  }
  testingSms.value = true
  try {
    await adminApi.testSms(testPhone.value.trim())
    ElMessage.success('测试短信已发送，请检查手机')
  } finally {
    testingSms.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.settings-card {
  background: #fff;
  border-radius: 20px;
  padding: 22px;
  box-shadow: var(--mm-shadow);
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.card-head h3 {
  margin: 0;
  font-size: 17px;
}

.card-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #94a3b8;
}

.section {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid #f1f5f9;
}

.section-title {
  margin-bottom: 4px;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: #a0aec4;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.label {
  display: block;
  margin: 14px 0 7px;
  font-size: 12px;
  font-weight: 650;
  color: #475569;
}

.test-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.test-tip {
  font-size: 11.5px;
  color: #94a3b8;
}

.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 13px 0;
  border-bottom: 1px solid #f1f5f9;
}

.switch-row:last-child {
  border-bottom: none;
}

.switch-row div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.switch-row b {
  font-size: 13px;
}

.switch-row span {
  font-size: 11.5px;
  color: #94a3b8;
}

@media (max-width: 768px) {
  .settings-card {
    padding: 16px;
  }
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
