package com.nougyou.entrust.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nougyou.entrust.dto.EntrustScheduleConfigForm;
import com.nougyou.entrust.dto.EntrustScheduleConfigVO;
import com.nougyou.entrust.entity.EntrustSettleConfig;
import com.nougyou.entrust.mapper.EntrustSettleConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 委托结算设置：单行配置的读取、保存与执行留痕。
 *
 * <p>接口文档 API-095 备注「实际项目可改为每月 1 号定时任务」，因此调度时间不能在 application.yml 里写死，
 * 统一存进 entrust_settle_config，由后台「结算设置」维护，改完即生效。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntrustScheduleConfigService {

    /** 单行配置固定主键 */
    private static final long CONFIG_ID = 1L;
    private static final int DEFAULT_LOOKBACK_MONTHS = 12;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final EntrustSettleConfigMapper configMapper;

    /** 部署总闸：关掉后连调度器都不会装配，页面上的开关只做记录不生效 */
    @Value("${nougyou.entrust.schedule.enabled:true}")
    private boolean masterEnabled;

    public boolean masterEnabled() {
        return masterEnabled;
    }

    /**
     * 读取配置；首次访问（或配置被清空）时落一条默认值，保证前端永远有东西可显示。
     */
    @Transactional
    public EntrustSettleConfig require() {
        EntrustSettleConfig config = configMapper.selectById(CONFIG_ID);
        if (config != null) {
            return config;
        }
        EntrustSettleConfig created = new EntrustSettleConfig();
        created.setSettleEnabled(1);
        created.setSettleDay(1);
        created.setSettleTime("01:00");
        created.setExpireEnabled(1);
        created.setExpireTime("00:30");
        created.setLookbackMonths(DEFAULT_LOOKBACK_MONTHS);
        created.setRemark("系统初始化默认配置，可在「结算设置」中调整");
        configMapper.insert(created);
        log.info("[委托设置] 未找到配置，已按默认值初始化");
        return configMapper.selectById(CONFIG_ID);
    }

    public EntrustScheduleConfigVO get() {
        return toVO(require());
    }

    @Transactional
    public EntrustScheduleConfigVO save(EntrustScheduleConfigForm form, Long userId) {
        EntrustSettleConfig config = require();
        config.setSettleEnabled(Boolean.TRUE.equals(form.getSettleEnabled()) ? 1 : 0);
        config.setSettleDay(form.getSettleDay());
        config.setSettleTime(form.getSettleTime());
        config.setExpireEnabled(Boolean.TRUE.equals(form.getExpireEnabled()) ? 1 : 0);
        config.setExpireTime(form.getExpireTime());
        if (form.getLookbackMonths() != null) {
            config.setLookbackMonths(form.getLookbackMonths());
        }
        // 备注：允许清空，不做默认填充，避免写死的时间描述与真实配置打架
        config.setRemark(StringUtils.hasText(form.getRemark()) ? form.getRemark().trim() : null);
        config.setUpdateUserId(userId);
        configMapper.updateById(config);
        // 保存设置即视为「按新配置重新开始」：清空今日标记，否则当天已执行过会导致新时刻永远不生效。
        // 先写时间再清记录，同一事务完成，不会出现"用旧时刻抢跑一次"。
        clearTodayMarks(userId);
        log.info("[委托设置] 已更新：自动结算 {}（每月 {} 日 {}），到期自动终止 {}（每天 {}）；今日执行标记已清空",
                config.getSettleEnabled() == 1 ? "开启" : "关闭", config.getSettleDay(), config.getSettleTime(),
                config.getExpireEnabled() == 1 ? "开启" : "关闭", config.getExpireTime());
        return toVO(configMapper.selectById(CONFIG_ID));
    }

    /** 记录一次自动结算，供「同一天只跑一次」判断与页面回显 */
    @Transactional
    public void markSettle(LocalDate date, String result) {
        EntrustSettleConfig config = require();
        config.setLastSettleDate(date);
        config.setLastSettleResult(result == null || result.length() <= 500 ? result : result.substring(0, 500));
        configMapper.updateById(config);
    }

    /** 记录一次到期扫描 */
    @Transactional
    public void markExpire(LocalDate date) {
        EntrustSettleConfig config = require();
        config.setLastExpireDate(date);
        configMapper.updateById(config);
    }

    /**
     * 重置「今日已执行」标记，供答辩 / 联调时反复演示定时触发。
     *
     * <p>只清执行记录（上次结算日、上次结果、上次到期扫描日），不动结算时间等业务设置。
     * 清空后下一个调度心跳（每分钟一次）会重新判断是否到点，因此演示时把时刻设成下一分钟即可。</p>
     */
    @Transactional
    public EntrustScheduleConfigVO resetToday(Long userId) {
        require();
        clearTodayMarks(userId);
        log.info("[委托设置] 已重置今日执行标记，下一分钟心跳可重新触发（操作人 {}）", userId);
        return get();
    }

    /**
     * 显式置空执行记录：updateById 会忽略 null 字段，必须用 UpdateWrapper 才能清空。
     */
    private void clearTodayMarks(Long userId) {
        configMapper.update(null, Wrappers.<EntrustSettleConfig>lambdaUpdate()
                .set(EntrustSettleConfig::getLastSettleDate, null)
                .set(EntrustSettleConfig::getLastSettleResult, null)
                .set(EntrustSettleConfig::getLastExpireDate, null)
                .set(EntrustSettleConfig::getUpdateUserId, userId)
                .set(EntrustSettleConfig::getUpdateTime, LocalDateTime.now())
                .eq(EntrustSettleConfig::getId, CONFIG_ID));
    }

    private EntrustScheduleConfigVO toVO(EntrustSettleConfig config) {
        return EntrustScheduleConfigVO.builder()
                .settleEnabled(config.getSettleEnabled() != null && config.getSettleEnabled() == 1)
                .settleDay(config.getSettleDay())
                .settleTime(config.getSettleTime())
                .expireEnabled(config.getExpireEnabled() != null && config.getExpireEnabled() == 1)
                .expireTime(config.getExpireTime())
                .lookbackMonths(config.getLookbackMonths())
                .lastSettleDate(config.getLastSettleDate() == null ? null : config.getLastSettleDate().toString())
                .lastSettleResult(config.getLastSettleResult())
                .lastExpireDate(config.getLastExpireDate() == null ? null : config.getLastExpireDate().toString())
                .remark(config.getRemark())
                .updateTime(config.getUpdateTime() == null ? null : config.getUpdateTime().format(DATE_TIME))
                .masterEnabled(masterEnabled)
                .build();
    }
}
