package com.nougyou.ai.tool;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nougyou.ai.dto.row.ProductMonthSaleRow;
import com.nougyou.ai.mapper.AiSalesStatMapper;
import com.nougyou.ai.mapper.AiToolQueryMapper;
import com.nougyou.order.entity.Order;
import com.nougyou.order.entity.OrderItem;
import com.nougyou.order.mapper.OrderItemMapper;
import com.nougyou.order.mapper.OrderMapper;
import com.nougyou.product.entity.Product;
import com.nougyou.product.entity.ProductCategory;
import com.nougyou.product.mapper.ProductCategoryMapper;
import com.nougyou.product.mapper.ProductMapper;
import com.nougyou.project.entity.FarmProject;
import com.nougyou.project.mapper.FarmProjectMapper;
import com.nougyou.system.entity.SysUser;
import com.nougyou.system.mapper.SysUserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 客服的数据库查询工具集（Spring AI Tool Calling）。
 *
 * <p>设计要点：
 * <ul>
 *   <li>按请求实例化：每次对话 new 一个，绑定当前用户与角色，避免 ThreadLocal 在 Reactor 线程切换中丢失、也避免并发串号。</li>
 *   <li>只读：全部走 MyBatis-Plus 参数化查询，不接受模型传入的 SQL 片段。</li>
 *   <li>数据隔离：凡是「用户私有数据」（订单、销量、我的商品）一律在 SQL 层强制叠加
 *       buyer_id / farmer_id = 当前登录用户的条件，模型无论怎么诱导都改不了这个约束；
 *       私有数据在结果集层面不再二次过滤，避免「查全表再筛」的思维。</li>
 *   <li>公开数据（在售商品、上架农家乐、分类）不按用户过滤，但未上架/草稿内容对非属主不可见。</li>
 *   <li>输出精简：给模型返回可读文本而非 JSON，降低 token 与幻觉概率，单次最多 {@value #MAX_LIMIT} 条。</li>
 * </ul>
 */
@Slf4j
public class AiDataTools {

    /** 单次查询返回条数上限，避免把整张表塞进上下文 */
    private static final int MAX_LIMIT = 20;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String ROLE_ADMIN = "ADMIN";
    private static final String ROLE_FARMER = "FARMER";

    private static final Map<Integer, String> ORDER_STATUS = Map.of(
            0, "待付款", 1, "待发货", 2, "待收货", 3, "已完成", 4, "已取消", 5, "售后中");
    private static final Map<Integer, String> PAY_STATUS = Map.of(0, "未支付", 1, "已支付", 2, "已退款");

    private final Long userId;
    private final Set<String> roles;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final FarmProjectMapper projectMapper;
    private final SysUserMapper userMapper;
    private final AiSalesStatMapper salesStatMapper;
    private final AiToolQueryMapper toolQueryMapper;

    public AiDataTools(Long userId, Set<String> roles,
                       ProductMapper productMapper,
                       ProductCategoryMapper categoryMapper,
                       OrderMapper orderMapper,
                       OrderItemMapper orderItemMapper,
                       FarmProjectMapper projectMapper,
                       SysUserMapper userMapper,
                       AiSalesStatMapper salesStatMapper,
                       AiToolQueryMapper toolQueryMapper) {
        this.userId = userId;
        this.roles = roles == null ? Set.of() : roles;
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.projectMapper = projectMapper;
        this.userMapper = userMapper;
        this.salesStatMapper = salesStatMapper;
        this.toolQueryMapper = toolQueryMapper;
    }

    // ------------------------------------------------------------------ 商品

    @Tool(description = """
            查询平台在售农产品。用户询问「有没有卖什么」「某商品多少钱」「有什么水果/蔬菜/土特产」时调用。
            返回商品ID、名称、价格、库存、销量、产地、商家，最多 8 条。""")
    public String searchProducts(
            @ToolParam(description = "商品名称关键词，可为空", required = false) String keyword,
            @ToolParam(description = "分类名称，如 水果、蔬菜、土特产，可为空", required = false) String category,
            @ToolParam(description = "价格上限（元），可为空", required = false) Double maxPrice,
            @ToolParam(description = "返回条数 1-20，默认 8", required = false) Integer limit) {

        var query = Wrappers.<Product>lambdaQuery()
                .eq(Product::getShelfStatus, 1)
                .gt(Product::getStock, 0);

        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            query.and(w -> w.like(Product::getName, kw).or().like(Product::getOrigin, kw));
        }
        if (StringUtils.hasText(category) && !"全部".equals(category.trim())) {
            List<Long> categoryIds = categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                            .like(ProductCategory::getName, category.trim()))
                    .stream().map(ProductCategory::getId).toList();
            if (categoryIds.isEmpty()) {
                return "平台没有名为「" + category.trim() + "」的商品分类";
            }
            query.in(Product::getCategoryId, categoryIds);
        }
        if (maxPrice != null && maxPrice > 0) {
            query.le(Product::getPrice, BigDecimal.valueOf(maxPrice));
        }
        query.orderByDesc(Product::getSaleCount).orderByAsc(Product::getPrice)
                .last("LIMIT " + clamp(limit, 8));

        List<Product> products = productMapper.selectList(query);
        if (products.isEmpty()) {
            return "没有找到符合条件的在售商品";
        }
        Map<Long, String> farmerNames = farmerNames(products.stream().map(Product::getFarmerId).toList());
        Map<Long, String> categoryNames = categoryNames(products.stream().map(Product::getCategoryId).toList());

        StringBuilder sb = new StringBuilder("共找到 ").append(products.size()).append(" 件在售商品：\n");
        for (Product p : products) {
            sb.append("- [ID:").append(p.getId()).append("] ").append(p.getName())
                    .append(" | ").append(money(p.getPrice())).append("元/").append(nullToDash(p.getUnit()))
                    .append(" | 库存").append(p.getStock())
                    .append(" | 已售").append(p.getSaleCount())
                    .append(" | 分类：").append(categoryNames.getOrDefault(p.getCategoryId(), "-"))
                    .append(" | 产地：").append(nullToDash(p.getOrigin()))
                    .append(" | 商家：").append(farmerNames.getOrDefault(p.getFarmerId(), "-"))
                    .append("\n");
        }
        return sb.toString();
    }

    @Tool(description = "查询单个农产品的详情，包括价格、库存、销量、产地、商家、商品简介。用户想看某个商品具体情况或追问 ID 对应商品时调用。")
    public String getProductDetail(
            @ToolParam(description = "商品ID，来自商品列表里的 ID") Long productId) {
        if (productId == null) {
            return "请提供商品 ID";
        }
        Product p = productMapper.selectById(productId);
        if (p == null) {
            return "商品不存在或已删除";
        }
        // 未上架/草稿商品属于商家私有数据：仅属主本人与管理员可见，避免按 ID 递增枚举
        if (!Objects.equals(p.getShelfStatus(), 1)
                && !Objects.equals(p.getFarmerId(), userId) && !isAdmin()) {
            return "没有找到商品 ID 为 " + productId + " 的在售商品";
        }
        String farmer = farmerNames(List.of(p.getFarmerId())).getOrDefault(p.getFarmerId(), "-");
        return "商品：" + p.getName() + "\n"
                + "商品ID：" + p.getId() + "\n"
                + "价格：" + money(p.getPrice()) + " 元/" + nullToDash(p.getUnit()) + "\n"
                + "库存：" + p.getStock() + "，累计销量：" + p.getSaleCount() + "\n"
                + "产地：" + nullToDash(p.getOrigin()) + "\n"
                + "商家：" + farmer + "\n"
                + "是否扶贫产品：" + (Objects.equals(p.getIsPoverty(), 1) ? "是" : "否") + "\n"
                + "上架状态：" + (Objects.equals(p.getShelfStatus(), 1) ? "在售" : "已下架") + "\n"
                + "简介：" + plainText(p.getDescription(), 120);
    }

    @Tool(description = "列出平台的全部农产品分类，用户问「都有哪些品类」或不确定该查哪个分类时先调用。")
    public String listProductCategories() {
        List<ProductCategory> categories = categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getStatus, 1)
                .orderByAsc(ProductCategory::getSort));
        if (categories.isEmpty()) {
            return "平台暂未配置商品分类";
        }
        return "平台商品分类：" + categories.stream()
                .filter(c -> Objects.equals(c.getParentId(), 0L) || c.getParentId() == null)
                .map(ProductCategory::getName)
                .collect(Collectors.joining("、"));
    }

    // ------------------------------------------------------------------ 订单

    @Tool(description = """
            查询当前用户自己的订单列表。买家查自己的购买订单，商家查自己店铺的订单。
            用户问「我的订单到哪了」「有几个待发货」「最近买了什么」时调用。""")
    public String listMyOrders(
            @ToolParam(description = "订单状态，可选：待付款/待发货/待收货/已完成/已取消/售后中，不传表示全部", required = false) String status,
            @ToolParam(description = "返回条数 1-20，默认 5", required = false) Integer limit) {

        log.info("AI工具 listMyOrders userId={} roles={} status={} limit={}", userId, roles, status, limit);
        if (userId == null) {
            return "未识别到当前登录用户，请重新登录后再试";
        }
        if (isAdmin()) {
            return "管理员请说明要查询的订单号，或使用后台订单管理功能按条件检索";
        }
        var query = Wrappers.<Order>lambdaQuery().orderByDesc(Order::getCreateTime);

        // 数据边界：只查「我买的」或「我卖的」，两个条件都绑定当前登录用户，模型无法绕过
        query.and(w -> w.eq(Order::getBuyerId, userId).or().eq(Order::getFarmerId, userId));
        Integer statusCode = parseOrderStatus(status);
        if (statusCode != null) {
            query.eq(Order::getOrderStatus, statusCode);
        }
        query.last("LIMIT " + clamp(limit, 5));

        List<Order> orders = orderMapper.selectList(query);
        if (orders.isEmpty()) {
            return "没有查询到符合条件的订单";
        }
        Map<Long, String> itemSummary = itemSummary(orders.stream().map(Order::getId).toList());

        StringBuilder sb = new StringBuilder("共 ").append(orders.size()).append(" 笔订单：\n");
        for (Order o : orders) {
            sb.append("- 订单号 ").append(o.getOrderNo())
                    .append(" | ").append(Objects.equals(o.getFarmerId(), userId) ? "我卖出的" : "我购买的")
                    .append(" | ").append(ORDER_STATUS.getOrDefault(o.getOrderStatus(), "未知状态"))
                    .append(" | 实付 ").append(money(o.getPayAmount())).append(" 元")
                    .append(" | ").append(itemSummary.getOrDefault(o.getId(), "-"))
                    .append(" | 下单 ").append(format(o.getCreateTime()))
                    .append("\n");
        }
        return sb.toString();
    }

    @Tool(description = """
            按订单号查询订单详情与商品明细。只有订单的买家、卖家本人（或管理员）可以查询。
            用户提供订单号、或追问某笔订单具体买了什么时调用。""")
    public String getOrderDetail(
            @ToolParam(description = "订单号，形如 O202611220001") String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return "请提供订单号";
        }
        if (userId == null) {
            return "未识别到当前登录用户，请重新登录后再试";
        }
        log.info("AI工具 getOrderDetail userId={} orderNo={}", userId, orderNo);
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, orderNo.trim()).last("LIMIT 1"));
        if (order == null) {
            return "没有找到订单号为「" + orderNo.trim() + "」的订单";
        }
        boolean owner = Objects.equals(order.getBuyerId(), userId) || Objects.equals(order.getFarmerId(), userId);
        if (!owner && !isAdmin()) {
            return "该订单不属于当前用户，无法查询";
        }

        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, order.getId()));
        StringBuilder sb = new StringBuilder();
        sb.append("订单号：").append(order.getOrderNo()).append("\n")
                .append("状态：").append(ORDER_STATUS.getOrDefault(order.getOrderStatus(), "未知"))
                .append("（").append(PAY_STATUS.getOrDefault(order.getPayStatus(), "-")).append("）\n")
                .append("商品金额：").append(money(order.getTotalAmount())).append(" 元，运费：")
                .append(money(order.getFreight())).append(" 元，实付：").append(money(order.getPayAmount())).append(" 元\n")
                .append("下单时间：").append(format(order.getCreateTime())).append("\n");
        if (order.getPayTime() != null) {
            sb.append("支付时间：").append(format(order.getPayTime())).append("\n");
        }
        if (StringUtils.hasText(order.getLogisticsNo())) {
            sb.append("物流：").append(nullToDash(order.getLogisticsCompany())).append(" ").append(order.getLogisticsNo()).append("\n");
        }
        sb.append("商品明细：\n");
        for (OrderItem item : items) {
            sb.append("- ").append(item.getProductName())
                    .append(" × ").append(item.getQuantity())
                    .append("，小计 ").append(money(item.getSubtotal())).append(" 元\n");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 农家乐

    @Tool(description = "查询平台已上架的农家乐/采摘项目，可按关键词或地区匹配。用户问「附近有什么好玩的」「有没有采摘园」时调用。")
    public String searchFarmProjects(
            @ToolParam(description = "关键词，可为空", required = false) String keyword,
            @ToolParam(description = "返回条数 1-20，默认 5", required = false) Integer limit) {

        var query = Wrappers.<FarmProject>lambdaQuery()
                .eq(FarmProject::getAuditStatus, 1)
                .eq(FarmProject::getShelfStatus, 1);
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            query.and(w -> w.like(FarmProject::getTitle, kw)
                    .or().like(FarmProject::getAddress, kw)
                    .or().like(FarmProject::getProjectType, kw));
        }
        query.orderByDesc(FarmProject::getViewCount).last("LIMIT " + clamp(limit, 5));

        List<FarmProject> projects = projectMapper.selectList(query);
        if (projects.isEmpty()) {
            return "没有找到符合条件的农家乐项目";
        }
        Map<Long, String> farmerNames = farmerNames(projects.stream().map(FarmProject::getFarmerId).toList());
        StringBuilder sb = new StringBuilder("共 ").append(projects.size()).append(" 个项目：\n");
        for (FarmProject p : projects) {
            sb.append("- [ID:").append(p.getId()).append("] ").append(p.getTitle())
                    .append(" | ").append(nullToDash(p.getProjectType()))
                    .append(" | ").append(nullToDash(p.getAddress()))
                    .append(" | 价格：").append(nullToDash(p.getPriceDesc()))
                    .append(" | 可接待 ").append(p.getCapacity() == null ? "-" : p.getCapacity() + " 人")
                    .append(" | 商家：").append(farmerNames.getOrDefault(p.getFarmerId(), "-"))
                    .append("\n");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 经营数据

    @Tool(description = """
            查询当前商家自己名下的商品与库存（含已下架、零库存商品），仅农户商家可用。
            商家问「我有哪些商品」「哪些快没货了」「我上架了几件」时调用。""")
    public String listMyProducts(
            @ToolParam(description = "只看库存不高于该值的商品，可为空", required = false) Integer lowStockThreshold,
            @ToolParam(description = "返回条数 1-20，默认 10", required = false) Integer limit) {

        if (userId == null) {
            return "未识别到当前登录用户，请重新登录后再试";
        }
        if (!isFarmer()) {
            return "该工具仅对农户商家开放";
        }
        log.info("AI工具 listMyProducts userId={} lowStock={} limit={}", userId, lowStockThreshold, limit);
        // 数据边界：farmer_id 固定为当前登录用户，商家之间互不可见
        var query = Wrappers.<Product>lambdaQuery().eq(Product::getFarmerId, userId);
        if (lowStockThreshold != null && lowStockThreshold >= 0) {
            query.le(Product::getStock, lowStockThreshold);
        }
        query.orderByAsc(Product::getStock).orderByAsc(Product::getId)
                .last("LIMIT " + clamp(limit, 10));

        List<Product> products = productMapper.selectList(query);
        if (products.isEmpty()) {
            return "你名下没有符合条件的商品";
        }
        StringBuilder sb = new StringBuilder("你名下共 ").append(products.size()).append(" 件商品：\n");
        for (Product p : products) {
            sb.append("- ").append(p.getName())
                    .append(" | ").append(money(p.getPrice())).append("元/").append(nullToDash(p.getUnit()))
                    .append(" | 库存 ").append(p.getStock())
                    .append(" | 已售 ").append(p.getSaleCount())
                    .append(" | ").append(Objects.equals(p.getShelfStatus(), 1) ? "在售" : "已下架")
                    .append("\n");
        }
        return sb.toString();
    }

    @Tool(description = """
            查询当前商家自己近几个月的销量与销售额，含热销商品与库存。仅农户商家可用。
            商家问「我最近卖得怎么样」「哪个商品卖得好」「要不要备货」时调用。""")
    public String getMySalesOverview(
            @ToolParam(description = "统计月数 1-12，默认 3", required = false) Integer months) {
        if (userId == null) {
            return "未识别到当前登录用户，请重新登录后再试";
        }
        if (!isFarmer()) {
            // 管理员没有「自己的」经营数据；跨商家汇总属于后台职能，不在对话里开放
            return isAdmin()
                    ? "管理员查看商家销量请使用后台「销量统计 / 可行性分析」页面"
                    : "该工具仅对农户商家开放";
        }
        int range = months == null || months < 1 || months > 12 ? 3 : months;
        LocalDateTime end = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime start = end.minusMonths(range);

        List<ProductMonthSaleRow> rows = salesStatMapper.selectProductMonthSales(userId, null, start, end);
        if (rows.isEmpty()) {
            return "近 " + range + " 个月没有已支付订单记录";
        }
        long totalQty = rows.stream().mapToLong(r -> r.getQty() == null ? 0 : r.getQty()).sum();
        BigDecimal totalAmount = rows.stream()
                .map(r -> r.getAmount() == null ? BigDecimal.ZERO : r.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<Long, Long> qtyByProduct = rows.stream().collect(Collectors.groupingBy(
                ProductMonthSaleRow::getProductId,
                Collectors.summingLong(r -> r.getQty() == null ? 0 : r.getQty())));
        List<Long> topIds = qtyByProduct.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue(Comparator.reverseOrder()))
                .limit(3).map(Map.Entry::getKey).toList();
        Map<Long, Product> products = topIds.isEmpty() ? Map.of()
                : productMapper.selectBatchIds(topIds).stream().collect(Collectors.toMap(Product::getId, Function.identity()));

        StringBuilder sb = new StringBuilder();
        sb.append("近 ").append(range).append(" 个月：总销量 ").append(totalQty)
                .append(" 件，销售额 ").append(money(totalAmount)).append(" 元\n");
        sb.append("热销商品：\n");
        for (Long id : topIds) {
            Product p = products.get(id);
            sb.append("- ").append(p == null ? "商品" + id : p.getName())
                    .append("：").append(qtyByProduct.get(id)).append(" 件")
                    .append(p == null ? "" : "，当前库存 " + p.getStock() + " " + nullToDash(p.getUnit()))
                    .append("\n");
        }
        sb.append("按月趋势：\n");
        Map<String, long[]> byMonth = rows.stream().collect(Collectors.groupingBy(
                ProductMonthSaleRow::getMonth,
                java.util.TreeMap::new,
                Collectors.collectingAndThen(Collectors.toList(), list -> new long[]{
                        list.stream().mapToLong(r -> r.getQty() == null ? 0 : r.getQty()).sum()})));
        byMonth.forEach((month, qty) -> sb.append("- ").append(month).append("：").append(qty[0]).append(" 件\n"));
        return sb.toString();
    }

    @Tool(description = "查询平台整体概览：在售商品数、入驻商家数、累计订单数、农家乐项目数。用户问「平台有多少商家/商品」时调用。")
    public String getPlatformSummary() {
        long products = productMapper.selectCount(Wrappers.<Product>lambdaQuery().eq(Product::getShelfStatus, 1));
        long farmers = toolQueryMapper.countUsersByRole(ROLE_FARMER);
        long orders = orderMapper.selectCount(Wrappers.<Order>lambdaQuery().eq(Order::getPayStatus, 1));
        long projects = projectMapper.selectCount(Wrappers.<FarmProject>lambdaQuery()
                .eq(FarmProject::getAuditStatus, 1).eq(FarmProject::getShelfStatus, 1));
        return "平台概览：在售农产品 " + products + " 件，入驻商家 " + farmers
                + " 家，已支付订单 " + orders + " 笔，在售农家乐项目 " + projects + " 个";
    }

    // ------------------------------------------------------------------ 内部

    private boolean isAdmin() {
        return roles.contains(ROLE_ADMIN);
    }

    private boolean isFarmer() {
        return roles.contains(ROLE_FARMER);
    }

    private Map<Long, String> farmerNames(Collection<Long> farmerIds) {
        List<Long> ids = farmerIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(SysUser::getId,
                        u -> StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername(),
                        (a, b) -> a));
    }

    private Map<Long, String> categoryNames(Collection<Long> categoryIds) {
        List<Long> ids = categoryIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return categoryMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getName, (a, b) -> a));
    }

    /** 订单列表只展示首个商品名 + 件数，避免逐单查明细 */
    private Map<Long, String> itemSummary(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                        .in(OrderItem::getOrderId, orderIds)).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId,
                        Collectors.collectingAndThen(Collectors.toList(), list -> {
                            OrderItem first = list.get(0);
                            int qty = list.stream().mapToInt(i -> i.getQuantity() == null ? 0 : i.getQuantity()).sum();
                            return first.getProductName() + (list.size() > 1 ? " 等 " + list.size() + " 种" : "")
                                    + " × " + qty;
                        })));
    }

    private Integer parseOrderStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String text = status.trim();
        if ("全部".equals(text) || "所有".equals(text)) {
            return null;
        }
        return ORDER_STATUS.entrySet().stream()
                .filter(e -> e.getValue().equals(text))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    private static int clamp(Integer limit, int defaultValue) {
        if (limit == null || limit < 1) {
            return defaultValue;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private static String money(BigDecimal value) {
        return value == null ? "0.00" : value.stripTrailingZeros().toPlainString();
    }

    private static String nullToDash(String value) {
        return StringUtils.hasText(value) ? value : "-";
    }

    private static String format(LocalDateTime time) {
        return time == null ? "-" : time.format(DATE_TIME);
    }

    /** 富文本转纯文本并截断，避免把 HTML 塞进上下文 */
    private static String plainText(String html, int maxLength) {
        if (!StringUtils.hasText(html)) {
            return "暂无简介";
        }
        String text = html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "…";
    }
}
