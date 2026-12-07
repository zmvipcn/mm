<template>
  <section class="settings-card" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>系统配置</h3>
        <p>站点信息、注册与反馈开关，保存后立即生效</p>
      </div>
      <el-button type="primary" :icon="Check" :loading="saving" @click="save">保存配置</el-button>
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

const loading = ref(false)
const saving = ref(false)
const form = reactive({
  site_name: 'MM',
  site_description: '跨平台即时通讯',
  announcement: '',
  support_email: '',
  register_enabled: true,
  feedback_enabled: true,
  app_download_note: ''
})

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
    await adminApi.saveSettings({
      site_name: form.site_name.trim(),
      site_description: form.site_description.trim(),
      announcement: form.announcement.trim(),
      support_email: form.support_email.trim(),
      register_enabled: form.register_enabled ? '1' : '0',
      feedback_enabled: form.feedback_enabled ? '1' : '0',
      app_download_note: form.app_download_note.trim()
    })
    ElMessage.success('配置已保存')
  } finally {
    saving.value = false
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
