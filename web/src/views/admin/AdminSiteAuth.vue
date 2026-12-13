<template>
  <section class="site-page">
    <div class="table-card">
      <div class="table-head">
        <div>
          <h3>网站授权</h3>
          <p>自动显示接入本站 API 的网站，勾选后允许对应网站接收系统消息或 APP 推送</p>
        </div>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>

      <el-empty
        v-if="!loading && !sites.length"
        :image-size="70"
        description="暂无接入网站，请先在「API 密钥」中创建并配置安全域名"
      />

      <div v-else class="site-list" v-loading="loading">
        <article v-for="site in sites" :key="site.id" class="site-card">
          <div class="site-main">
            <div class="site-mark">{{ site.name.slice(0, 1).toUpperCase() }}</div>
            <div class="site-info">
              <div class="site-name">
                <b>{{ site.name }}</b>
                <el-tag size="small" :type="site.status === 1 ? 'success' : 'info'" effect="light" round>
                  {{ site.status === 1 ? '已接入' : '已停用' }}
                </el-tag>
              </div>
              <span class="site-domain">{{ site.domains || '未配置安全域名' }}</span>
              <span class="site-used">
                最近调用：{{ site.last_used_at ? formatFullTime(site.last_used_at) : '暂无' }}
              </span>
            </div>
          </div>
          <div class="site-auth">
            <div class="auth-item">
              <div>
                <b>系统消息推送</b>
                <span>可接收本站定向通知</span>
              </div>
              <el-switch
                :model-value="site.allow_notice"
                :disabled="!can('sites.edit')"
                :loading="savingId === site.id"
                @change="(v: boolean) => toggle(site, 'allow_notice', v)"
              />
            </div>
            <div class="auth-item">
              <div>
                <b>APP 推送</b>
                <span>可获取本站上传的客户端</span>
              </div>
              <el-switch
                :model-value="site.allow_app"
                :disabled="!can('sites.edit')"
                :loading="savingId === site.id"
                @change="(v: boolean) => toggle(site, 'allow_app', v)"
              />
            </div>
          </div>
        </article>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { SiteAuth } from '../../api/types'
import { formatFullTime } from '../../utils/format'
import { can } from '../../utils/permission'

const sites = ref<SiteAuth[]>([])
const loading = ref(false)
const savingId = ref(0)

async function load() {
  loading.value = true
  try {
    const res = await adminApi.sites()
    sites.value = res.list
  } finally {
    loading.value = false
  }
}

async function toggle(site: SiteAuth, key: 'allow_notice' | 'allow_app', value: boolean) {
  savingId.value = site.id
  try {
    const updated = await adminApi.updateSite(site.id, { [key]: value })
    Object.assign(site, updated)
    ElMessage.success(value ? '已开启授权' : '已关闭授权')
  } finally {
    savingId.value = 0
  }
}

onMounted(load)
</script>

<style scoped>
.table-card {
  background: #fff;
  border-radius: 20px;
  padding: 20px;
  box-shadow: var(--mm-shadow);
}
.table-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}
.table-head h3 {
  margin: 0;
  font-size: 16px;
}
.table-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #94a3b8;
}
.site-list {
  display: grid;
  gap: 12px;
}
.site-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  border: 1px solid #eef2ff;
  border-radius: 16px;
  padding: 16px;
  background: linear-gradient(135deg, #ffffff, #f8faff);
}
.site-main {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.site-mark {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}
.site-info {
  min-width: 0;
}
.site-name {
  display: flex;
  align-items: center;
  gap: 8px;
}
.site-name b {
  font-size: 14px;
}
.site-domain {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  color: #4f46e5;
  word-break: break-all;
}
.site-used {
  display: block;
  margin-top: 3px;
  font-size: 11px;
  color: #94a3b8;
}
.site-auth {
  display: flex;
  gap: 20px;
  flex-shrink: 0;
}
.auth-item {
  display: flex;
  align-items: center;
  gap: 12px;
}
.auth-item b {
  display: block;
  font-size: 12px;
}
.auth-item span {
  display: block;
  font-size: 10px;
  color: #94a3b8;
}
@media (max-width: 720px) {
  .site-card {
    flex-direction: column;
    align-items: stretch;
  }
  .site-auth {
    justify-content: space-between;
  }
}
</style>
