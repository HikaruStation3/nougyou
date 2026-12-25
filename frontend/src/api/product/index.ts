import request from "@/utils/request";

const PRODUCT_BASE_URL = "/api/v1/products";
const ADMIN_PRODUCT_BASE_URL = "/api/v1/admin/products";

export interface ProductQueryParams {
  pageNum?: number;
  pageSize?: number;
  categoryId?: string;
  keyword?: string;
  minPrice?: number;
  maxPrice?: number;
  isPoverty?: number;
  sortBy?: string;
}

export interface ProductItem {
  id: string;
  farmerId?: string;
  farmerName?: string;
  shopName?: string;
  categoryId?: string;
  categoryName?: string;
  name: string;
  cover?: string;
  price?: number;
  originalPrice?: number;
  stock?: number;
  unit?: string;
  weight?: number;
  origin?: string;
  isPoverty?: number;
  saleCount?: number;
  shelfStatus: number;
  createTime?: string;
}

export interface ProductDetailItem extends ProductItem {
  images?: string[];
  description?: string;
  entrustId?: string;
}

export interface CategoryItem {
  id: string;
  name: string;
  parentId?: string;
  icon?: string;
  sort?: number;
  /** 状态：1启用 0禁用 */
  status?: number;
  children?: CategoryItem[];
}

export interface CategoryForm {
  name?: string;
  parentId?: string;
  icon?: string;
  sort?: number;
  status?: number;
}

const ProductAPI = {
  /* ---------------- 公开（API-041 商品详情） ---------------- */
  getDetail(id: string) {
    return request<any, ProductDetailItem>({
      url: `${PRODUCT_BASE_URL}/${id}`,
      method: "get",
    });
  },

  /* ---------------- 管理端（商品列表与分类维护） ---------------- */
  getAdminPage(queryParams: ProductQueryParams) {
    return request<any, PageResult<ProductItem>>({
      url: ADMIN_PRODUCT_BASE_URL,
      method: "get",
      params: queryParams,
    });
  },

  getAdminCategories() {
    return request<any, CategoryItem[]>({
      url: `${ADMIN_PRODUCT_BASE_URL}/categories`,
      method: "get",
    });
  },

  createCategory(data: CategoryForm) {
    return request<any, CategoryItem>({
      url: `${ADMIN_PRODUCT_BASE_URL}/categories`,
      method: "post",
      data,
    });
  },

  updateCategory(id: string, data: CategoryForm) {
    return request<any, CategoryItem>({
      url: `${ADMIN_PRODUCT_BASE_URL}/categories/${id}`,
      method: "put",
      data,
    });
  },

  deleteCategory(id: string) {
    return request<any, void>({
      url: `${ADMIN_PRODUCT_BASE_URL}/categories/${id}`,
      method: "delete",
    });
  },
};

export default ProductAPI;
