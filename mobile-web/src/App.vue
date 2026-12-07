<template>
  <router-view />
</template>

<style>
:root {
  --brand: #1677ff;
}

body {
  margin: 0;
  background: #f7f8fa;
  font-family: -apple-system, BlinkMacSystemFont, 'Helvetica Neue', 'PingFang SC', 'Microsoft YaHei', sans-serif;
  color: #323233;
}

.page {
  min-height: 100vh;
  max-width: 640px;
  margin: 0 auto;
  padding-bottom: 24px;
  box-sizing: border-box;
}

.section {
  margin-top: 12px;
}

/* 平板/桌面访问时固定底部按钮与内容同宽，避免横跨整屏 */
.fab {
  max-width: 640px;
  left: 50% !important;
  right: auto !important;
  transform: translateX(-50%);
}
</style>
