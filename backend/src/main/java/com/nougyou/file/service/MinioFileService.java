package com.nougyou.file.service;

import com.nougyou.common.exception.BusinessException;
import com.nougyou.config.MinioProperties;
import com.nougyou.file.dto.UploadVO;
import com.nougyou.file.enums.FileBizType;
import io.minio.BucketExistsArgs;
import io.minio.DeleteBucketPolicyArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 文件存储（NFR-011）。
 * <p>
 * 双桶模型：
 * <ul>
 *   <li><b>公开桶</b>（{@code minio.bucket}）：商品图、头像、短视频、演示素材，匿名可读，返回固定直链；</li>
 *   <li><b>私有桶</b>（{@code minio.private-bucket}）：身份证、贫困证明等敏感材料，禁止匿名访问。
 *       上传后业务表只保存 {@code /api/v1/files/secure/...} 引用，读取时由服务端下发短期签名地址。</li>
 * </ul>
 * 公开文件在 MinIO 不可用时可退回本地磁盘；敏感材料不做本地兜底，避免明文落盘。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioFileService {

    private static final String LOCAL_URL_PREFIX = "/api/v1/files/local/";
    /** 私有文件的持久引用前缀；库表存这个值，不存会过期的签名地址 */
    public static final String SECURE_URL_PREFIX = "/api/v1/files/secure/";
    /** 签名地址有效期：够管理员看完材料，又不至于长期外泄 */
    private static final int PREVIEW_EXPIRE_HOURS = 2;
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM");

    /** 扩展名与 MIME 的固定映射，避免信任客户端传来的 Content-Type */
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "mp4", "video/mp4");

    private final MinioClient minioClient;
    private final MinioProperties properties;

    /** 用 public-endpoint 生成的签名客户端，避免每次列表渲染都重建 */
    private volatile MinioClient presignClientCache;
    private volatile String presignClientEndpoint;

    @Value("${nougyou.file.local-dir:./uploads}")
    private String localDir;

    /**
     * 按业务类型上传文件（API-113）。
     */
    public UploadVO upload(MultipartFile file, String bizTypeCode) {
        FileBizType bizType = FileBizType.of(bizTypeCode);
        StoredFile stored = store(file, bizType);
        return UploadVO.builder()
                .url(stored.url())
                .path(stored.path())
                .privateFile(bizType.isSensitive())
                .bizType(bizType.getCode())
                .name(stored.originalName())
                .size(stored.size())
                .contentType(stored.contentType())
                .build();
    }

    /**
     * 旧版上传接口（POST /api/v1/files）保留兼容：
     * 视频按 mp4 归档到 video 目录，其余图片统一归档到 product 目录。
     */
    public FileInfo uploadLegacy(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String extension = extension(originalName(file)).toLowerCase();
        FileBizType bizType = "mp4".equals(extension) ? FileBizType.VIDEO : FileBizType.PRODUCT;
        StoredFile stored = store(file, bizType);
        return new FileInfo(stored.originalName(), stored.url(), stored.objectName());
    }

    /**
     * 把库里的持久引用转换为浏览器可访问的地址。
     * 私有文件生成短期签名地址；公开文件、历史本地地址、演示素材原样返回。
     * 生成签名是本地计算，不依赖 MinIO 在线，因此列表渲染不会因对象存储故障变慢。
     */
    public String toAccessibleUrl(String storedPath) {
        if (!StringUtils.hasText(storedPath) || !storedPath.startsWith(SECURE_URL_PREFIX)) {
            return storedPath;
        }
        String objectName = storedPath.substring(SECURE_URL_PREFIX.length());
        try {
            return presignedUrl(objectName, properties.getPrivateBucket());
        } catch (Exception ex) {
            log.warn("生成私有文件签名地址失败（{}）", ex.getMessage());
            return "";
        }
    }

    public void delete(String filePath) {
        if (!StringUtils.hasText(filePath)) {
            return;
        }
        if (filePath.startsWith(LOCAL_URL_PREFIX)) {
            deleteLocal(filePath.substring(LOCAL_URL_PREFIX.length()));
            return;
        }

        String bucket = properties.getBucket();
        String objectName = filePath;
        if (filePath.startsWith(SECURE_URL_PREFIX)) {
            bucket = properties.getPrivateBucket();
            objectName = filePath.substring(SECURE_URL_PREFIX.length());
        } else {
            String privateMarker = "/" + properties.getPrivateBucket() + "/";
            String publicMarker = "/" + properties.getBucket() + "/";
            if (filePath.contains(privateMarker)) {
                bucket = properties.getPrivateBucket();
                objectName = filePath.substring(filePath.indexOf(privateMarker) + privateMarker.length());
            } else if (filePath.contains(publicMarker)) {
                objectName = filePath.substring(filePath.indexOf(publicMarker) + publicMarker.length());
            }
        }
        int queryIndex = objectName.indexOf('?');
        if (queryIndex >= 0) {
            objectName = objectName.substring(0, queryIndex);
        }
        if (!StringUtils.hasText(objectName) || objectName.startsWith("/")
                || objectName.contains(":") || objectName.contains("..")) {
            throw new BusinessException("非法的文件路径");
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .build());
        } catch (Exception ex) {
            throw new BusinessException("文件删除失败：" + ex.getMessage());
        }
    }

    /* ------------------------------ 校验与存储 ------------------------------ */

    private StoredFile store(MultipartFile file, FileBizType bizType) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String originalName = originalName(file);
        String extension = extension(originalName).toLowerCase();
        if (!bizType.getExtensions().contains(extension)) {
            throw new BusinessException(bizType.getLabel() + "仅支持 " + bizType.extensionText() + " 格式");
        }
        if (file.getSize() > bizType.getMaxSize()) {
            throw new BusinessException(bizType.getLabel() + "大小不能超过 " + bizType.maxSizeText());
        }

        String objectName = bizType.getCode() + "/" + LocalDate.now().format(MONTH_FORMAT)
                + "/" + UUID.randomUUID() + (extension.isEmpty() ? "" : "." + extension);
        String contentType = CONTENT_TYPES.getOrDefault(extension, "application/octet-stream");

        if (bizType.isSensitive()) {
            return storePrivate(file, originalName, objectName, contentType);
        }
        return storePublic(file, originalName, objectName, contentType);
    }

    /** 公开文件：MinIO 优先，失败退回本地磁盘 */
    private StoredFile storePublic(MultipartFile file, String originalName, String objectName,
                                   String contentType) {
        try {
            putObject(file, objectName, contentType, properties.getBucket(), true);
            String url = publicUrl(objectName);
            return new StoredFile(originalName, objectName, url, url, file.getSize(), contentType);
        } catch (Exception ex) {
            log.warn("MinIO 不可用（{}），改用本地磁盘存储", ex.getMessage());
            return uploadToLocal(file, originalName, objectName, contentType);
        }
    }

    /** 敏感材料：只进私有桶，不落本地磁盘；对象存储不可用时明确失败 */
    private StoredFile storePrivate(MultipartFile file, String originalName, String objectName,
                                    String contentType) {
        try {
            putObject(file, objectName, contentType, properties.getPrivateBucket(), false);
        } catch (Exception ex) {
            log.error("私有文件上传失败：{}", ex.getMessage());
            throw new BusinessException("对象存储不可用，身份证/贫困证明暂时无法上传，请稍后重试");
        }
        String path = SECURE_URL_PREFIX + objectName;
        String preview;
        try {
            preview = presignedUrl(objectName, properties.getPrivateBucket());
        } catch (Exception ex) {
            log.warn("生成私有文件预览地址失败（{}）", ex.getMessage());
            preview = "";
        }
        return new StoredFile(originalName, objectName, preview, path, file.getSize(), contentType);
    }

    private String originalName(MultipartFile file) {
        String originalName = StringUtils.hasText(file.getOriginalFilename())
                ? file.getOriginalFilename() : "file";
        // 去掉 IE / 部分客户端带上的完整路径，避免文件名里混入目录
        int slash = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
        return slash >= 0 ? originalName.substring(slash + 1) : originalName;
    }

    /* ------------------------------ MinIO ------------------------------ */

    private void putObject(MultipartFile file, String objectName, String contentType,
                           String bucket, boolean publicRead) throws Exception {
        ensureBucket(bucket, publicRead);
        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(inputStream, file.getSize(), -1)
                    .contentType(contentType)
                    .build());
        }
    }

    private void ensureBucket(String bucket, boolean publicRead) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        if (publicRead) {
            // 公开桶：固定直链，不做预签名，避免图片过期
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                    .bucket(bucket)
                    .config(publicReadPolicy(bucket))
                    .build());
        } else {
            // 私有桶：确保没有任何匿名读策略（新建桶默认私有，这里防御历史配置）
            try {
                minioClient.deleteBucketPolicy(DeleteBucketPolicyArgs.builder().bucket(bucket).build());
            } catch (Exception ignored) {
                // 本来就没有策略时会报 NoSuchBucketPolicy，忽略即可
            }
        }
    }

    private String publicReadPolicy(String bucket) {
        return "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
                + "\"Principal\":{\"AWS\":[\"*\"]},"
                + "\"Action\":[\"s3:GetObject\"],"
                + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
    }

    private String publicUrl(String objectName) {
        String endpoint = StringUtils.hasText(properties.getPublicEndpoint())
                ? properties.getPublicEndpoint()
                : properties.getEndpoint();
        if (endpoint != null && endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        return endpoint + "/" + properties.getBucket() + "/" + objectName;
    }

    private String presignedUrl(String objectName, String bucket) throws Exception {
        return presignClient().getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                .method(Method.GET)
                .bucket(bucket)
                .object(objectName)
                .expiry(PREVIEW_EXPIRE_HOURS, TimeUnit.HOURS)
                .build());
    }

    /**
     * 容器部署时 endpoint 是服务名（minio:9000），浏览器解析不了；
     * 签名地址必须用 public-endpoint 生成，否则前端拿到的是内网主机名。
     */
    private MinioClient presignClient() {
        String endpoint = StringUtils.hasText(properties.getPublicEndpoint())
                ? properties.getPublicEndpoint() : properties.getEndpoint();
        if (endpoint == null || endpoint.equals(properties.getEndpoint())) {
            return minioClient;
        }
        if (presignClientCache == null || !endpoint.equals(presignClientEndpoint)) {
            presignClientCache = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentials(properties.getAccessKey(), properties.getSecretKey())
                    .build();
            presignClientEndpoint = endpoint;
        }
        return presignClientCache;
    }

    /* ------------------------------ 本地兜底 ------------------------------ */

    private StoredFile uploadToLocal(MultipartFile file, String originalName, String objectName,
                                     String contentType) {
        Path root = Paths.get(localDir).toAbsolutePath().normalize();
        Path target = root.resolve(objectName).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("非法的文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target);
        } catch (IOException ex) {
            throw new BusinessException("文件保存失败：" + ex.getMessage());
        }
        String url = LOCAL_URL_PREFIX + objectName;
        return new StoredFile(originalName, objectName, url, url, file.getSize(), contentType);
    }

    private void deleteLocal(String objectName) {
        Path root = Paths.get(localDir).toAbsolutePath().normalize();
        Path target = root.resolve(objectName).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("非法的文件路径");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            throw new BusinessException("文件删除失败：" + ex.getMessage());
        }
    }

    /**
     * 取扩展名（不含点）；没有扩展名时返回空字符串。
     */
    private String extension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex >= 0 && dotIndex < fileName.length() - 1
                ? fileName.substring(dotIndex + 1) : "";
    }

    private record StoredFile(String originalName, String objectName, String url, String path,
                              long size, String contentType) {
    }

    public record FileInfo(String name, String url, String objectName) {
    }
}
