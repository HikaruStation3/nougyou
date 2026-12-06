package com.nougyou.entrust.controller;

import com.nougyou.common.api.ApiResponse;
import com.nougyou.common.page.PageResult;
import com.nougyou.entrust.dto.EntrustQuery;
import com.nougyou.entrust.dto.EntrustScheduleConfigForm;
import com.nougyou.entrust.dto.EntrustScheduleConfigVO;
import com.nougyou.entrust.dto.EntrustVO;
import com.nougyou.entrust.dto.ScheduleRunVO;
import com.nougyou.entrust.dto.SettleForm;
import com.nougyou.entrust.dto.SettlementVO;
import com.nougyou.entrust.service.EntrustScheduleConfigService;
import com.nougyou.entrust.service.EntrustScheduleService;
import com.nougyou.entrust.service.EntrustService;
import com.nougyou.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台委托结算：API-095 生成月度结算单、委托关系查询，以及定时任务的设置与手工触发。
 */
@RestController
@RequestMapping({"/api/v1/admin/entrusts", "/api/admin/entrusts"})
@RequiredArgsConstructor
public class EntrustAdminController {

    private final EntrustService entrustService;
    private final EntrustScheduleService scheduleService;
    private final EntrustScheduleConfigService configService;

    @GetMapping
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<PageResult<EntrustVO>> page(EntrustQuery query) {
        return ApiResponse.ok(entrustService.adminPage(query));
    }

    @PostMapping("/{id}/settle")
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<SettlementVO> settle(@PathVariable Long id, @Valid @RequestBody SettleForm form) {
        return ApiResponse.ok(entrustService.settle(id, form.getSettleMonth()));
    }

    /**
     * 读取定时任务设置：每月几号、几点结算，到期是否自动终止，以及上次执行情况。
     */
    @GetMapping("/schedule/config")
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<EntrustScheduleConfigVO> getScheduleConfig() {
        return ApiResponse.ok(configService.get());
    }

    /**
     * 保存定时任务设置，保存后下一分钟即按新设置执行，无需重启。
     */
    @PutMapping("/schedule/config")
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<EntrustScheduleConfigVO> saveScheduleConfig(
            @Valid @RequestBody EntrustScheduleConfigForm form) {
        return ApiResponse.ok(configService.save(form, SecurityUtils.currentUserIdOrNull()));
    }

    /**
     * 手工执行一次委托结算定时任务（到期终止 + 周期结算），忽略时间设置，幂等，可反复点击。
     */
    @PostMapping("/schedule/run")
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<ScheduleRunVO> runSchedule() {
        return ApiResponse.ok(scheduleService.runAll());
    }

    /**
     * 重置「今日已执行」标记：清掉上次结算日与上次到期扫描日，让调度器在当前时刻重新判断。
     *
     * <p>用途是演示/联调：把结算时刻设成下一分钟后点一下，再等一分钟就能看到定时任务自己触发，
     * 不必等到第二天。只清执行记录，不改动结算时间等业务设置。</p>
     */
    @PostMapping("/schedule/reset")
    @PreAuthorize("hasAuthority('entrust:settle')")
    public ApiResponse<EntrustScheduleConfigVO> resetScheduleToday() {
        return ApiResponse.ok(configService.resetToday(SecurityUtils.currentUserIdOrNull()));
    }
}
