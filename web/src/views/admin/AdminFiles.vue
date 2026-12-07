<template>
  <section class="table-card">
    <div class="table-head">
      <div class="filters">
        <el-select v-model="scope" style="width: 136px" @change="load(1)">
          <el-option label="聊天上传文件" value="uploads" />
          <el-option label="安装包 / 下载" value="downloads" />
        </el-select>
        <el-input
          v-model="q"
          placeholder="搜索文件名 / 路径"
          :prefix-icon="Search"
          clearable
          style="width: 240px"
          @keyup.enter="load(1)"
        />
        <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button>
        <el-button :icon="Refresh" @click="refresh">刷新</el-button>
      </div>
      <div class="file-summary">
        <span>共 {{ total }} 个文件</span>
        <b>{{ formatSize(totalSize) }}</b>
      </div>
    </div>

    <el-table :data="files" v-loading="loading" row-key="url">
      <el-table-column label="文件" min-width="280">
        <template #default="{ row }">
          <div class="file-cell">
            <span class="file-ext">{{ (row.ext || 'file').replace('.', '').toUpperCase() || 'FILE' }}</span>
            <div>
              <b class="ellipsis">{{ row.name }}</b>
              <span class="ellipsis">{{ row.path }}</span>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="大小" width="110">
        <template #default="{ row }">{{ formatSize(row.size) }}</template>
      </el-table-column>
      <el-table-column label="修改时间" width="170">
        <template #default="{ row }">{{ formatFullTime(row.mod_time) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <div class="row-actions">
            <el-button size="small" text type="primary" :icon="View" @click="openFile(row)">
              查看
            </el-button>
            <el-button size="small" text :icon="Link" @click="copyLink(row)">复制链接</el-button>
            <el-button size="small" text type="danger" :icon="Delete" @click="remove(row)">
              删除
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <span class="total-text">第 {{ page }} 页</span>
      <el-pagination
        v-model:current-page="page"
        :page-size="size"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="load"
      />
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Link, Refresh, Search, View } from '@element-plus/icons-vue'
import { adminApi } from '../../api'
import type { FileEntry } from '../../api/types'
import { formatFullTime } from '../../utils/format'

const scope = ref('uploads')
const q = ref('')
const page = ref(1)
const size = ref(30)
const files = ref<FileEntry[]>([])
const total = ref(0)
const totalSize = ref(0)
const loading = ref(false)

function formatSize(size: number) {
  if (!size) return '0 B'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  if (size < 1024 * 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  return `${(size / 1024 / 1024 / 1024).toFixed(2)} GB`
}

async function load(targetPage = page.value) {
  loading.value = true
  try {
    const params: Record<string, any> = { scope: scope.value, page: targetPage, size: size.value }
    if (q.value.trim()) params.q = q.value.trim()
    const res = await adminApi.files(params)
    files.value = res.list
    total.value = res.total
    totalSize.value = res.total_size
    page.value = res.page
  } finally {
    loading.value = false
  }
}

function refresh() {
  q.value = ''
  load(1)
}

function openFile(row: FileEntry) {
  window.open(row.url, '_blank', 'noopener')
}

async function copyLink(row: FileEntry) {
  const full = `${location.origin}${row.url}`
  try {
    await navigator.clipboard.writeText(full)
    ElMessage.success('链接已复制')
  } catch {
    ElMessage.info(full)
  }
}

async function remove(row: FileEntry) {
  await ElMessageBox.confirm(`确定删除文件 ${row.name}？删除后不可恢复。`, '删除文件', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  await adminApi.deleteFile(scope.value, row.path)
  ElMessage.success('文件已删除')
  load()
}

onMounted(() => load(1))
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
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}

.file-summary {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 12px;
  color: #94a3b8;
}

.file-summary b {
  font-size: 15px;
  color: #1e293b;
}

.file-cell {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.file-ext {
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: #eef2ff;
  color: #6366f1;
  font-size: 9px;
  font-weight: 800;
  letter-spacing: 0.02em;
}

.file-cell div {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.file-cell b {
  font-size: 13px;
}

.file-cell span {
  font-size: 11px;
  color: #94a3b8;
}

.row-actions {
  display: flex;
  gap: 2px;
  flex-wrap: wrap;
}

.pager {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.total-text {
  font-size: 12px;
  color: #94a3b8;
}

.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 768px) {
  .table-card {
    padding: 14px;
  }
  .file-summary {
    width: 100%;
  }
}
</style>
