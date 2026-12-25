import request from "@/utils/request";
import type { OptionItem } from "@/api/common";

const DEPT_BASE_URL = "/api/v1/depts";

const DeptAPI = {
  /** 获取部门下拉数据源 */
  getOptions() {
    return request<any, OptionItem[]>({ url: `${DEPT_BASE_URL}/options`, method: "get" });
  },
};

export default DeptAPI;
