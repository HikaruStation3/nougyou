import request from "@/utils/request";

const ADMIN_PROJECT_BASE_URL = "/api/v1/admin/projects";

export interface ProjectQueryParams {
  pageNum?: number;
  pageSize?: number;
  projectType?: string;
  address?: string;
  keyword?: string;
  auditStatus?: number;
}

export interface ProjectItem {
  id: string;
  farmerId?: string;
  farmerName?: string;
  shopName?: string;
  title: string;
  projectType: string;
  cover?: string;
  images?: string[];
  address?: string;
  intro?: string;
  priceDesc?: string;
  capacity?: number;
  contactPhone?: string;
  businessHours?: string;
  auditStatus: number;
  auditRemark?: string;
  shelfStatus: number;
  viewCount?: number;
  createTime?: string;
}

export interface ProjectAuditForm {
  auditStatus: number;
  auditRemark?: string;
}

const ProjectAPI = {
  /* ---------------- 管理员（API-039 审核列表与审核） ---------------- */
  getAdminPage(queryParams: ProjectQueryParams) {
    return request<any, PageResult<ProjectItem>>({
      url: ADMIN_PROJECT_BASE_URL,
      method: "get",
      params: queryParams,
    });
  },

  audit(id: string, data: ProjectAuditForm) {
    return request<any, ProjectItem>({
      url: `${ADMIN_PROJECT_BASE_URL}/${id}/audit`,
      method: "put",
      data,
    });
  },
};

export default ProjectAPI;
