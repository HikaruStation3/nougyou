<!-- 单图上传组件 -->
<template>
  <div class="single-upload-wrapper">
    <el-upload
      class="single-upload"
      list-type="picture-card"
      :show-file-list="false"
      :accept="props.accept"
      :disabled="uploading !== null"
      :before-upload="handleBeforeUpload"
      :http-request="handleUpload"
      :on-success="onSuccess"
      :on-error="onError"
    >
      <template #default>
        <template v-if="modelValue">
          <el-image
            class="single-upload__image"
            :src="modelValue"
            :preview-src-list="[modelValue]"
            @click.stop="handlePreview"
          />
          <el-icon class="single-upload__delete-btn" @click.stop="handleDelete">
            <CircleCloseFilled />
          </el-icon>
        </template>
        <template v-else>
          <el-icon>
            <Plus />
          </el-icon>
        </template>
      </template>
    </el-upload>
    <div v-if="uploading !== null" class="single-upload__progress">上传中 {{ uploading }}%</div>
  </div>
</template>

<script setup lang="ts">
import { UploadRawFile, UploadRequestOptions } from "element-plus";
import FileAPI, { type FileBizType, type FileInfo } from "@/api/file";

const props = defineProps({
  /**
   * 上传业务类型：指定后走 POST /files/upload，按业务分类落到 MinIO 对应目录；
   * 不指定则沿用旧接口 POST /files（按 product / video 归档）。
   */
  bizType: {
    type: String as PropType<FileBizType>,
    default: undefined,
  },
  /**
   * 请求携带的额外参数
   */
  data: {
    type: Object,
    default: () => {
      return {};
    },
  },
  /**
   * 上传文件的参数名
   */
  name: {
    type: String,
    default: "file",
  },
  /**
   * 最大文件大小（单位：MB）
   */
  maxFileSize: {
    type: Number,
    default: 10,
  },

  /**
   * 上传图片格式，默认支持所有图片（image/*)，指定格式示例：'.png,.jpg,.jpeg,.gif,.bmp'
   */
  accept: {
    type: String,
    default: "image/*",
  },

  /**
   * 自定义样式，用于设置组件的宽度和高度等其他样式
   */
  style: {
    type: Object,
    default: () => {
      return {
        width: "150px",
        height: "150px",
      };
    },
  },
});

const modelValue = defineModel("modelValue", {
  type: String,
  default: () => "",
});

/** 上传进度百分比；null 表示当前没有上传 */
const uploading = ref<number | null>(null);

/**
 * 限制用户上传文件的格式和大小
 */
function handleBeforeUpload(file: UploadRawFile) {
  // 校验文件类型：虽然 accept 属性限制了用户在文件选择器中可选的文件类型，但仍需在上传时再次校验文件实际类型，确保符合 accept 的规范
  const acceptTypes = props.accept.split(",").map((type) => type.trim());

  // 检查文件格式是否符合 accept
  const isValidType = acceptTypes.some((type) => {
    if (type === "image/*") {
      // 如果是 image/*，检查 MIME 类型是否以 "image/" 开头
      return file.type.startsWith("image/");
    } else if (type.startsWith(".")) {
      // 如果是扩展名 (.png, .jpg)，检查文件名是否以指定扩展名结尾
      return file.name.toLowerCase().endsWith(type);
    } else {
      // 如果是具体的 MIME 类型 (image/png, image/jpeg)，检查是否完全匹配
      return file.type === type;
    }
  });

  if (!isValidType) {
    ElMessage.warning("上传文件的格式不正确，仅支持 " + props.accept);
    return false;
  }

  // 限制文件大小
  if (file.size > props.maxFileSize * 1024 * 1024) {
    ElMessage.warning("上传图片不能大于" + props.maxFileSize + "M");
    return false;
  }
  return true;
}

/*
 * 上传图片
 */
function handleUpload(options: UploadRequestOptions) {
  return new Promise((resolve, reject) => {
    const file = options.file;

    // 指定了业务类型：走 API-113，由后端按 bizType 决定目录与校验规则
    if (props.bizType) {
      uploading.value = 0;
      FileAPI.uploadWithBizType(file, props.bizType, (percent) => {
        uploading.value = percent;
      })
        .then((data) => resolve(data))
        .catch((error) => {
          uploading.value = null;
          reject(error);
        });
      return;
    }

    const formData = new FormData();
    formData.append(props.name, file);

    // 处理附加参数
    Object.keys(props.data).forEach((key) => {
      formData.append(key, props.data[key]);
    });

    FileAPI.upload(formData)
      .then((data) => {
        resolve(data);
      })
      .catch((error) => {
        reject(error);
      });
  });
}

/**
 * 预览图片
 */
function handlePreview() {
  console.log("预览图片,停止冒泡");
}

/**
 * 删除图片
 */
function handleDelete() {
  modelValue.value = "";
}

/**
 * 上传成功回调
 *
 * @param fileInfo 上传成功后的文件信息
 */
const onSuccess = (fileInfo: FileInfo) => {
  uploading.value = null;
  ElMessage.success("上传成功");
  // 私有文件返回的 url 是短期签名，库表/表单要存持久引用 path
  modelValue.value = fileInfo.path || fileInfo.url;
};

/**
 * 上传失败回调
 */
const onError = (error: any) => {
  uploading.value = null;
  console.log("onError");
  ElMessage.error("上传失败: " + (error?.message || "请稍后重试"));
};
</script>

<style scoped lang="scss">
.single-upload-wrapper {
  position: relative;
  display: inline-block;
}

.single-upload__progress {
  position: absolute;
  bottom: 6px;
  left: 50%;
  padding: 2px 8px;
  font-size: 12px;
  color: #fff;
  white-space: nowrap;
  background: rgb(0 0 0 / 55%);
  border-radius: 10px;
  transform: translateX(-50%);
}

:deep(.el-upload--picture-card) {
  position: relative;
  width: v-bind("props.style.width ?? '150px'");
  height: v-bind("props.style.height ?? '150px'");
}

.single-upload {
  &__image {
    border-radius: 6px;
  }

  &__delete-btn {
    position: absolute;
    top: 1px;
    right: 1px;
    font-size: 16px;
    color: #ff7901;
    cursor: pointer;
    background: var(--el-bg-color);
    border-radius: 100%;

    :hover {
      color: #ff4500;
    }
  }
}
</style>
