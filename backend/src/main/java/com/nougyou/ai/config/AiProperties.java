package com.nougyou.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "nougyou.ai")
public class AiProperties {

    /**
     * 模型标识，仅用于会话记录展示。
     * 取值来自 spring.ai.openai.chat.options.model（真正调用用的模型），不在代码里写死，
     * 改 GLM_MODEL 环境变量即可同时作用于实际调用与会话记录。
     */
    private String modelName;
    /** 携带给模型的历史消息条数 */
    private int historySize = 10;
    /** SSE 超时时间（毫秒） */
    private long timeoutMs = 180_000L;
    /** 单次提问最大字数 */
    private int maxQuestionLength = 1000;
    /** 是否启用数据库查询工具（工具链调用）；模型不支持 function calling 时可关闭 */
    private boolean toolsEnabled = true;
}
