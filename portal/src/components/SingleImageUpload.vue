<template>
  <el-upload
    v-loading="uploading"
    class="single-upload"
    list-type="picture-card"
    :show-file-list="false"
    accept=".jpg,.jpeg,.png"
    :before-upload="handleBeforeUpload"
    :http-request="handleUpload"
  >
    <template v-if="modelValue">
      <img v-if="displayUrl" :src="displayUrl" class="single-upload__img" alt="图片" />
      <div v-else class="single-upload__private">
        <el-icon><Lock /></el-icon>
        <span>已上传</span>
      </div>
      <span class="single-upload__del" @click.stop="handleRemove">
        <el-icon><Delete /></el-icon>
      </span>
    </template>
    <el-icon v-else><Plus /></el-icon>
  </el-upload>
</template>

<script setup>
import { computed, ref } from "vue";
import { ElMessage } from "element-plus";
import { Delete, Lock, Plus } from "@element-plus/icons-vue";
import { uploadFile } from "../api/file";

const props = defineProps({
  modelValue: { type: String, default: "" },
  /** 业务类型：idcard / proof / product / avatar（API-113） */
  bizType: { type: String, default: "product" },
  /** 最大文件大小（MB） */
  maxSize: { type: Number, default: 5 }
});
const emit = defineEmits(["update:modelValue"]);

const uploading = ref(false);
/** 私有文件上传后拿到的短期签名地址，只用于当前表单预览，不写入业务字段 */
const previewUrl = ref("");

const displayUrl = computed(() => {
  if (previewUrl.value) return previewUrl.value;
  // 私有文件持久引用没有签名，不能直接给 <img>
  if (modelValue.value.startsWith("/api/v1/files/secure/")) return "";
  return modelValue.value;
});

function handleBeforeUpload(file) {
  if (!file.type.startsWith("image/")) {
    ElMessage.warning("只能上传图片文件");
    return false;
  }
  const ext = file.name.split(".").pop()?.toLowerCase();
  if (!["jpg", "jpeg", "png"].includes(ext)) {
    ElMessage.warning("图片仅支持 jpg / jpeg / png 格式");
    return false;
  }
  if (file.size > props.maxSize * 1024 * 1024) {
    ElMessage.warning(`图片大小不能超过 ${props.maxSize}MB`);
    return false;
  }
  return true;
}

async function handleUpload(options) {
  uploading.value = true;
  try {
    const info = await uploadFile(options.file, props.bizType);
    // 私有文件（身份证/贫困证明）的 url 是短期签名，库表要存持久引用 path
    previewUrl.value = info.url || "";
    emit("update:modelValue", info.path || info.url);
    ElMessage.success("上传成功");
    return info;
  } finally {
    uploading.value = false;
  }
}

function handleRemove() {
  previewUrl.value = "";
  emit("update:modelValue", "");
}
</script>

<style scoped>
.single-upload :deep(.el-upload--picture-card) {
  position: relative;
  width: 120px;
  height: 120px;
  overflow: hidden;
}

.single-upload__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.single-upload__private {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  width: 100%;
  height: 100%;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
}

.single-upload__del {
  position: absolute;
  top: 2px;
  right: 2px;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  color: #fff;
  background: rgba(0, 0, 0, 0.55);
  border-radius: 50%;
  cursor: pointer;
}
</style>
