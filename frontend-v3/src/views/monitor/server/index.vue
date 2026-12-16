<template>
  <div class="monitor-server-page">
    <AppPageHeader title="服务监控" description="查看服务器 CPU、内存、JVM 与磁盘运行状态" />

    <div class="monitor-server-page__grid">
      <AppCard title="CPU" padding="sm">
        <table class="server-table">
          <tbody>
            <tr>
              <th>核心数</th>
              <td>{{ server.cpu?.cpuNum ?? '-' }}</td>
            </tr>
            <tr>
              <th>用户使用率</th>
              <td>{{ server.cpu?.used ?? '-' }}%</td>
            </tr>
            <tr>
              <th>系统使用率</th>
              <td>{{ server.cpu?.sys ?? '-' }}%</td>
            </tr>
            <tr>
              <th>当前空闲率</th>
              <td>{{ server.cpu?.free ?? '-' }}%</td>
            </tr>
          </tbody>
        </table>
      </AppCard>

      <AppCard title="内存" padding="sm">
        <table class="server-table">
          <thead>
            <tr>
              <th>属性</th>
              <th>内存</th>
              <th>JVM</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <th>总内存</th>
              <td>{{ server.mem?.total ?? '-' }}G</td>
              <td>{{ server.jvm?.total ?? '-' }}M</td>
            </tr>
            <tr>
              <th>已用内存</th>
              <td>{{ server.mem?.used ?? '-' }}G</td>
              <td>{{ server.jvm?.used ?? '-' }}M</td>
            </tr>
            <tr>
              <th>剩余内存</th>
              <td>{{ server.mem?.free ?? '-' }}G</td>
              <td>{{ server.jvm?.free ?? '-' }}M</td>
            </tr>
            <tr>
              <th>使用率</th>
              <td :class="{ 'text-danger': (server.mem?.usage ?? 0) > 80 }">
                {{ server.mem?.usage ?? '-' }}%
              </td>
              <td :class="{ 'text-danger': (server.jvm?.usage ?? 0) > 80 }">
                {{ server.jvm?.usage ?? '-' }}%
              </td>
            </tr>
          </tbody>
        </table>
      </AppCard>

      <AppCard title="服务器信息" padding="sm">
        <table class="server-table">
          <tbody>
            <tr>
              <th>服务器名称</th>
              <td>{{ server.sys?.computerName ?? '-' }}</td>
            </tr>
            <tr>
              <th>操作系统</th>
              <td>{{ server.sys?.osName ?? '-' }}</td>
            </tr>
            <tr>
              <th>服务器IP</th>
              <td>{{ server.sys?.computerIp ?? '-' }}</td>
            </tr>
            <tr>
              <th>系统架构</th>
              <td>{{ server.sys?.osArch ?? '-' }}</td>
            </tr>
          </tbody>
        </table>
      </AppCard>

      <AppCard title="Java虚拟机信息" padding="sm">
        <table class="server-table">
          <tbody>
            <tr>
              <th>Java名称</th>
              <td>{{ server.jvm?.name ?? '-' }}</td>
            </tr>
            <tr>
              <th>Java版本</th>
              <td>{{ server.jvm?.version ?? '-' }}</td>
            </tr>
            <tr>
              <th>启动时间</th>
              <td>{{ server.jvm?.startTime ?? '-' }}</td>
            </tr>
            <tr>
              <th>运行时长</th>
              <td>{{ server.jvm?.runTime ?? '-' }}</td>
            </tr>
            <tr>
              <th>安装路径</th>
              <td>{{ server.jvm?.home ?? '-' }}</td>
            </tr>
            <tr>
              <th>项目路径</th>
              <td>{{ server.sys?.userDir ?? '-' }}</td>
            </tr>
            <tr>
              <th>运行参数</th>
              <td>{{ server.jvm?.inputArgs ?? '-' }}</td>
            </tr>
          </tbody>
        </table>
      </AppCard>
    </div>

    <AppCard title="磁盘状态" padding="sm">
      <el-table :data="server.sysFiles ?? []" size="small">
        <el-table-column label="盘符路径" align="center" prop="dirName" :show-overflow-tooltip="true" />
        <el-table-column label="文件系统" align="center" prop="sysTypeName" :show-overflow-tooltip="true" />
        <el-table-column label="盘符类型" align="center" prop="typeName" :show-overflow-tooltip="true" />
        <el-table-column label="总大小" align="center" prop="total" />
        <el-table-column label="可用大小" align="center" prop="free" />
        <el-table-column label="已用大小" align="center" prop="used" />
        <el-table-column label="已用百分比" align="center" prop="usage" width="120">
          <template #default="scope">
            <span :class="{ 'text-danger': (scope.row.usage ?? 0) > 80 }">
              {{ scope.row.usage ?? '-' }}%
            </span>
          </template>
        </el-table-column>
      </el-table>
    </AppCard>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import AppCard from '@/components/app/AppCard.vue'
import AppPageHeader from '@/components/app/AppPageHeader.vue'
import { getServer, type ServerInfo } from '@/api/monitor/server'
import modal from '@/utils/modal'

defineOptions({ name: 'MonitorServer' })

const server = ref<ServerInfo>({})

function getList(): void {
  modal.loading('正在加载服务监控数据，请稍候！')
  getServer()
    .then((response) => {
      server.value = response.data ?? {}
    })
    .catch((error: unknown) => {
      console.error('获取服务监控数据失败', error)
    })
    .finally(() => {
      modal.closeLoading()
    })
}

onMounted(() => {
  getList()
})
</script>

<style scoped lang="scss">
.monitor-server-page {
  display: flex;
  flex-direction: column;
  gap: var(--spacing-gap);
}

.monitor-server-page__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--spacing-gap);
}

.server-table {
  width: 100%;
  border-collapse: collapse;
  font-size: var(--font-size-sm, 13px);
}

.server-table th,
.server-table td {
  padding: 8px 10px;
  text-align: left;
  border-bottom: 1px solid var(--color-border, #ebeef5);
  line-height: 1.5;
}

.server-table th {
  width: 120px;
  font-weight: 500;
  color: var(--color-text-secondary, #909399);
  background: var(--color-bg-subtle, #fafafa);
}

.server-table thead th {
  width: auto;
}

.server-table td {
  color: var(--color-text, #303133);
  word-break: break-all;
}

.server-table tr:last-child th,
.server-table tr:last-child td {
  border-bottom: none;
}

.text-danger {
  color: var(--color-danger, #f56c6c);
  font-weight: 600;
}

@media (max-width: 1024px) {
  .monitor-server-page__grid {
    grid-template-columns: 1fr;
  }
}
</style>
