package com.nougyou.file.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 文件上传返回结构（API-113 UploadVO）。
 */
@Data
@Builder
public class UploadVO {

    /** 可访问的文件地址：公开文件为固定直链，私有文件为短期签名地址（仅用于即时预览） */
    private String url;

    /** 持久引用：公开文件与 url 相同，私有文件为 /api/v1/files/secure/...，业务表应保存此字段 */
    private String path;

    /** 是否为私有文件（身份证、贫困证明） */
    private Boolean privateFile;

    /** 业务类型 */
    private String bizType;

    /** 原始文件名 */
    private String name;

    /** 文件大小（字节） */
    private Long size;

    /** MIME 类型 */
    private String contentType;
}
