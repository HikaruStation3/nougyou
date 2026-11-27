<template>
  <div v-if="files.length" class="file-preview-list">
    <div v-for="(item, index) in files" :key="item.url" class="file-preview-item">
      <el-image
        v-if="isImageUrl(item.url)"
        :src="mediaUrl(item.url)"
        :preview-src-list="imageList"
        :initial-index="imageIndex(index)"
        :preview-teleported="true"
        fit="cover"
        class="file-preview-thumb"
      >
        <template #error>
          <div class="file-preview-broken">
            <el-icon><PictureFilled /></el-icon>
            <span>无法加载</span>
          </div>
        </template>
      </el-image>

      <button v-else type="button" class="file-preview-doc" @click="openFile(item.url)">
        <el-icon><Document /></el-icon>
        <span>{{ fileExtension(item.url).toUpperCase() || "文件" }}</span>
      </button>

      <span class="file-preview-label" :title="item.label">{{ item.label }}</span>
    </div>
  </div>
  <span v-else class="file-preview-empty">-</span>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { Document, PictureFilled } from "@element-plus/icons-vue";
import { fileExtension, isImageUrl, mediaUrl } from "@/utils/media";

const props = defineProps<{
  files: { label: string; url: string }[];
}>();

/** 预览组只放图片，避免 PDF 混进 el-image 的切换列表 */
const imageList = computed(() =>
  props.files.filter((item) => isImageUrl(item.url)).map((item) => mediaUrl(item.url)),
);

function imageIndex(index: number) {
  let cursor = 0;
  for (let i = 0; i < index; i += 1) {
    if (isImageUrl(props.files[i].url)) cursor += 1;
  }
  return cursor;
}

function openFile(url: string) {
  window.open(mediaUrl(url), "_blank", "noopener");
}
</script>

<style scoped lang="scss">
.file-preview-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 16px;
}

.file-preview-item {
  width: 104px;
  text-align: center;
}

.file-preview-thumb,
.file-preview-doc {
  width: 104px;
  height: 104px;
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  overflow: hidden;
  background: var(--el-fill-color-lighter);
  cursor: pointer;
  transition: border-color 0.2s;

  &:hover {
    border-color: var(--el-color-primary);
  }
}

.file-preview-doc {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--el-text-color-regular);
  font-size: 12px;

  .el-icon {
    font-size: 28px;
    color: var(--el-color-primary);
  }
}

.file-preview-broken {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: 100%;
  height: 100%;
  color: var(--el-text-color-placeholder);
  font-size: 12px;

  .el-icon {
    font-size: 22px;
  }
}

.file-preview-label {
  display: block;
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-regular);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-preview-empty {
  color: var(--el-text-color-placeholder);
}
</style>
