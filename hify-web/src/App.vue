<script setup lang="ts">
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  Setting,
  User,
  ChatDotRound,
  Fold,
  Expand,
} from '@element-plus/icons-vue'

const route = useRoute()
const collapsed = ref(false)

const APP_VERSION = 'v1.0.0'
</script>

<template>
  <el-container class="app-layout">
    <el-aside :width="collapsed ? '64px' : '232px'" class="app-aside">
      <!-- ── Logo 区 ── -->
      <div class="app-logo" :class="{ 'is-collapsed': collapsed }">
        <div class="logo-mark"></div>
        <div v-if="!collapsed" class="logo-text-wrap">
          <span class="logo-text">Hify</span>
          <span class="logo-tag">AI Agent Platform</span>
        </div>
      </div>

      <!-- ── 主导航 ── -->
      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="app-menu"
      >
        <el-menu-item index="/providers">
          <el-icon><Setting /></el-icon>
          <template #title>模型管理</template>
        </el-menu-item>
        <el-menu-item index="/agents">
          <el-icon><User /></el-icon>
          <template #title>Agent 管理</template>
        </el-menu-item>
        <el-menu-item index="/chat">
          <el-icon><ChatDotRound /></el-icon>
          <template #title>对话</template>
        </el-menu-item>
      </el-menu>

      <!-- ── 底部：折叠按钮 + 版本号 ── -->
      <div class="aside-footer" :class="{ 'is-collapsed': collapsed }">
        <button
          class="collapse-btn"
          :title="collapsed ? '展开' : '折叠'"
          @click="collapsed = !collapsed"
        >
          <el-icon><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
        </button>
        <span v-if="!collapsed" class="version">{{ APP_VERSION }}</span>
      </div>
    </el-aside>

    <el-main class="app-main">
      <router-view />
    </el-main>
  </el-container>
</template>

<style scoped>
.app-layout {
  height: 100vh;
}

/* ════════════════════════════════════════════════
 *  深色侧边栏
 * ════════════════════════════════════════════════ */
.app-aside {
  background: var(--color-bg-dark);
  border-right: 1px solid var(--color-sidebar-border);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  transition: width var(--duration-base) var(--easing-emphasized);
  position: relative;
}

/* 顶部细微亮线，制造科技感 */
.app-aside::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 1px;
  background: linear-gradient(
    90deg,
    transparent 0%,
    rgba(99, 102, 241, 0.6) 35%,
    rgba(34, 211, 238, 0.6) 65%,
    transparent 100%
  );
  opacity: 0.5;
}

/* ── Logo 区 ── */
.app-logo {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 20px;
  border-bottom: 1px solid var(--color-sidebar-border);
  flex-shrink: 0;
}
.app-logo.is-collapsed {
  padding: 0;
  justify-content: center;
}

.logo-mark {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-md);
  background: linear-gradient(135deg, var(--indigo-500) 0%, var(--cyan-400) 100%);
  box-shadow:
    0 0 18px rgba(99, 102, 241, 0.5),
    inset 0 1px 0 rgba(255, 255, 255, 0.18);
  position: relative;
  flex-shrink: 0;
}
.logo-mark::after {
  content: '';
  position: absolute;
  inset: 7px;
  border-radius: var(--radius-xs);
  background: rgba(255, 255, 255, 0.14);
}

.logo-text-wrap {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1;
  /* 主色渐变文字 */
  background: linear-gradient(135deg, var(--indigo-400) 0%, var(--cyan-400) 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  -webkit-text-fill-color: transparent;
}

.logo-tag {
  font-size: 10px;
  color: var(--color-sidebar-text-muted);
  text-transform: uppercase;
  letter-spacing: 0.08em;
  font-weight: 500;
  white-space: nowrap;
}

/* ── 菜单 ── */
.app-menu {
  flex: 1;
  padding: 12px;
  background: transparent;
  border-right: 0;
  overflow-y: auto;
  overflow-x: hidden;
}
.app-menu:not(.el-menu--collapse) {
  width: 100%;
}

:deep(.el-menu) {
  background: transparent;
  border-right: 0;
}

:deep(.el-menu-item) {
  color: var(--color-sidebar-text);
  height: 42px;
  line-height: 42px;
  border-radius: var(--radius-md);
  padding: 0 12px !important;
  margin: 2px 0;
  font-size: 13.5px;
  font-weight: 500;
  background: transparent;
  transition:
    background-color var(--duration-fast) var(--easing-standard),
    color var(--duration-fast) var(--easing-standard);
}

:deep(.el-menu-item .el-icon) {
  color: var(--color-sidebar-text-muted);
  font-size: 17px;
  margin-right: 10px;
  transition: color var(--duration-fast) var(--easing-standard);
}

:deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08) !important;
  color: var(--color-sidebar-text-active);
}
:deep(.el-menu-item:hover .el-icon) {
  color: var(--color-sidebar-text-active);
}

:deep(.el-menu-item.is-active) {
  background: rgba(255, 255, 255, 0.10) !important;
  color: var(--color-sidebar-text-active);
  position: relative;
}
:deep(.el-menu-item.is-active .el-icon) {
  color: var(--indigo-400);
}

/* 选中态左侧 3px 主色竖线 */
:deep(.el-menu-item.is-active::before) {
  content: '';
  position: absolute;
  left: -12px;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 18px;
  background: linear-gradient(180deg, var(--indigo-400), var(--cyan-400));
  border-radius: 0 var(--radius-xs) var(--radius-xs) 0;
  box-shadow: 0 0 8px rgba(99, 102, 241, 0.5);
}

/* 折叠态时菜单项居中 */
:deep(.el-menu--collapse .el-menu-item) {
  padding: 0 !important;
  justify-content: center;
}
:deep(.el-menu--collapse .el-menu-item .el-icon) {
  margin-right: 0;
}

/* ── 底部：折叠按钮 + 版本号 ── */
.aside-footer {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-top: 1px solid var(--color-sidebar-border);
  flex-shrink: 0;
}
.aside-footer.is-collapsed {
  justify-content: center;
  padding: 12px 0;
}

.collapse-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.10);
  color: rgba(255, 255, 255, 0.65);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition:
    background-color var(--duration-fast) var(--easing-standard),
    color var(--duration-fast) var(--easing-standard),
    border-color var(--duration-fast) var(--easing-standard);
}
.collapse-btn:hover {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(255, 255, 255, 0.20);
  color: white;
}
.collapse-btn .el-icon {
  font-size: 16px;
}

.version {
  font-size: 11px;
  color: var(--color-sidebar-text-muted);
  font-family: var(--font-family-mono);
  letter-spacing: 0.04em;
}

/* ════════════════════════════════════════════════
 *  主内容区
 * ════════════════════════════════════════════════ */
.app-main {
  padding: 0;
  background: var(--color-bg-canvas);
  overflow: auto;
}
</style>
