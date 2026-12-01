/**
 * File 文件上传类型定义
 */

/** 业务类型：决定存储目录与校验规则（API-113） */
export type FileBizType = "idcard" | "proof" | "product" | "video" | "avatar" | "news";

/** 文件信息 */
export interface FileInfo {
  /** 文件名称 */
  name: string;
  /** 可访问地址：公开文件为直链，私有文件为短期签名（用于即时预览） */
  url: string;
  /** 持久引用：公开文件与 url 相同；私有文件为 /api/v1/files/secure/...，业务表应保存此字段 */
  path?: string;
  /** 是否为私有文件（身份证、贫困证明） */
  privateFile?: boolean;
  /** 业务类型 */
  bizType?: FileBizType;
  /** 文件大小（字节） */
  size?: number;
  /** MIME 类型 */
  contentType?: string;
  /** 对象存储中的路径（旧版接口返回） */
  objectName?: string;
}
