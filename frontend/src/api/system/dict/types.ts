/**
 * Dict 字典类型定义（字典由后端静态下发，读多写少）
 */

/** 字典项选项 */
export interface DictItemOption {
  /** 字典项值 */
  value: number | string;
  /** 字典项标签 */
  label: string;
  /** 标签类型 */
  tagType?: "success" | "warning" | "info" | "primary" | "danger" | "";
}
