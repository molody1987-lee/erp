package com.example.erp.application.agent.port;

/**
 * 运行时实际装配信息（出站端口）。
 *
 * 用于把「服务端实际生效的规划器 / 数据源 / 模型」回传给调用方，
 * 避免评测脚本把命令行参数当成事实记录下来，导致基线不可比。
 */
public interface AgentRuntimeInfoPort {

    RuntimeInfo current();

    /**
     * @param planner       归一化后的规划器类型：rule / llm
     * @param plannerBean   实际装配的 Bean 类名
     * @param dataSource    实际数据源：http / mcp
     * @param model         模型名，规则版为 null
     * @param promptVersion 提示词版本，规则版为 null
     */
    record RuntimeInfo(
            String planner,
            String plannerBean,
            String dataSource,
            String model,
            String promptVersion
    ) {
    }
}
