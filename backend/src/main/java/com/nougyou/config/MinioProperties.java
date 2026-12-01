package com.nougyou.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    private String endpoint;

    /** 浏览器可访问的地址；为空时回退到 endpoint（容器部署时两者不同） */
    private String publicEndpoint;

    private String accessKey;
    private String secretKey;

    /** 公开桶：商品图、头像、短视频、演示素材，匿名可读 */
    private String bucket;

    /** 私有桶：身份证、贫困证明等敏感材料，禁止匿名访问，仅下发短期签名地址 */
    private String privateBucket;
}
