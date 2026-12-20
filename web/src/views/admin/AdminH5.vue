<template>
  <section class="h5-hub">
    <div class="h5-banner">
      <div class="h5-banner-icon">
        <el-icon><Grid /></el-icon>
      </div>
      <div class="h5-banner-text">
        <h2>H5后台 · 小程序总管理</h2>
        <p>统一管理小程序注册与各应用后台数据。新增 H5 小程序后，可在此扩展对应的应用后台。</p>
      </div>
    </div>

    <div v-if="tabs.length > 1" class="sub-tabs">
      <button
        v-for="item in tabs"
        :key="item.key"
        :class="{ active: tab === item.key }"
        @click="tab = item.key"
      >
        {{ item.label }}
      </button>
    </div>

    <AdminMiniSignup v-if="tab === 'signup'" />
    <AdminMiniPrograms v-else-if="tab === 'apps'" />
    <div v-else class="h5-empty">当前账号没有可管理的 H5 小程序后台</div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { Grid } from '@element-plus/icons-vue'
import AdminMiniPrograms from './AdminMiniPrograms.vue'
import AdminMiniSignup from './AdminMiniSignup.vue'
import { can } from '../../utils/permission'

type H5Tab = 'signup' | 'apps'

const tabs = computed(() => {
  const list: { key: H5Tab; label: string }[] = []
  if (can('miniapps.signup.view')) list.push({ key: 'signup', label: '活动报名后台' })
  if (can('miniapps.view')) list.push({ key: 'apps', label: '小程序管理' })
  return list
})

const tab = ref<H5Tab>(tabs.value[0]?.key || 'apps')
</script>

<style scoped>
.h5-hub {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.h5-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  border-radius: 18px;
  color: #fff;
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  box-shadow: 0 12px 28px rgba(99, 102, 241, 0.28);
}

.h5-banner-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 14px;
  font-size: 24px;
  background: rgba(255, 255, 255, 0.22);
  flex-shrink: 0;
}

.h5-banner-text h2 {
  margin: 0;
  font-size: 17px;
}

.h5-banner-text p {
  margin: 3px 0 0;
  font-size: 12px;
  line-height: 1.5;
  opacity: 0.88;
}

.sub-tabs {
  display: flex;
  gap: 8px;
  background: #fff;
  padding: 6px;
  border-radius: 999px;
  width: fit-content;
  box-shadow: var(--mm-shadow);
}

.sub-tabs button {
  border: 0;
  background: transparent;
  padding: 8px 22px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;
  color: #64748b;
  cursor: pointer;
}

.sub-tabs button.active {
  background: linear-gradient(135deg, #6366f1, #8b5cf6);
  color: #fff;
}

.h5-empty {
  padding: 40px 10px;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
}

@media (max-width: 640px) {
  .h5-banner {
    padding: 14px;
  }
  .h5-banner-text h2 {
    font-size: 15px;
  }
  .h5-banner-text p {
    font-size: 11px;
  }
  .sub-tabs {
    width: 100%;
  }
  .sub-tabs button {
    flex: 1;
    padding: 8px 10px;
  }
}
</style>
