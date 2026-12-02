package com.example.erp.architecture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AGENTS.md 关键约束的可执行版本（试点：erp-order）。
 *
 * 放在 starter 模块，因为只有它能同时看到 domain / application / infrastructure / interfaces。
 * 规则只覆盖「pom 依赖方向管不到」的包级与语义约束；模块依赖仍由 pom 强制。
 */
class ArchitectureTest {

    private static final String BASE_PACKAGE = "com.example.erp";

    /**
     * 防止规则空跑：确认扫描确实覆盖到各层真实类。
     */
    @Test
    void scan_should_find_project_classes() {
        List<String> classNames = scannedClasses().stream().map(Class::getName).toList();

        assertThat(classNames)
                .as("架构测试必须真正扫描到各层类，避免规则空跑")
                .contains(
                        "com.example.erp.interfaces.order.SalesOrderController",
                        "com.example.erp.application.order.query.PageSalesOrderQueryHandler",
                        "com.example.erp.domain.order.model.SalesOrderEntity",
                        "com.example.erp.infrastructure.order.persistence.OrderNoSequenceAdapter");
    }

    /**
     * AGENTS §7.7：Controller 禁止注入 Mapper、Repository 或 JdbcTemplate。
     */
    @Test
    void controllers_should_not_inject_mapper_or_repository() {
        List<String> violations = new ArrayList<>();

        for (Class<?> type : scannedClasses()) {
            if (!isController(type)) {
                continue;
            }
            for (Field field : type.getDeclaredFields()) {
                String fieldType = field.getType().getSimpleName();
                if (fieldType.endsWith("Mapper") || fieldType.endsWith("Repository")) {
                    violations.add(type.getName() + "#" + field.getName() + " -> " + fieldType);
                }
            }
        }

        assertThat(violations)
                .as("Controller 不得注入 Mapper/Repository（AGENTS §7.7）")
                .isEmpty();
    }

    /**
     * AGENTS §3.2.4：QueryHandler 不得标注 @Transactional，不得产生写操作。
     */
    @Test
    void query_handlers_should_not_be_transactional() {
        List<String> violations = new ArrayList<>();

        for (Class<?> type : scannedClasses()) {
            if (!type.getSimpleName().endsWith("QueryHandler")) {
                continue;
            }
            if (type.isAnnotationPresent(Transactional.class)) {
                violations.add(type.getName());
            }
            for (Method method : type.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Transactional.class)) {
                    violations.add(type.getName() + "#" + method.getName());
                }
            }
        }

        assertThat(violations)
                .as("QueryHandler 不得标注 @Transactional（AGENTS §3.2.4）")
                .isEmpty();
    }

    /**
     * AGENTS §3.1.6：写侧 Handler 禁止返回读模型（View）。
     */
    @Test
    void command_handlers_should_not_return_view() {
        List<String> violations = new ArrayList<>();

        for (Class<?> type : scannedClasses()) {
            if (!isCommandHandler(type)) {
                continue;
            }
            for (Method method : type.getDeclaredMethods()) {
                if (method.getName().equals("handle")
                        && method.getReturnType().getSimpleName().endsWith("View")) {
                    violations.add(type.getName() + "#handle -> " + method.getReturnType().getSimpleName());
                }
            }
        }

        assertThat(violations)
                .as("写侧 Handler 不得返回 View（AGENTS §3.1.6）")
                .isEmpty();
    }

    /**
     * AGENTS §4.3：领域异常统一继承 DomainException。
     */
    @Test
    void domain_exceptions_should_extend_domain_exception() {
        List<String> violations = new ArrayList<>();

        for (Class<?> type : scannedClasses()) {
            if (!type.getName().startsWith(BASE_PACKAGE + ".domain.")
                    || !type.getSimpleName().endsWith("Exception")) {
                continue;
            }
            if (!com.example.erp.domain.shared.exception.DomainException.class.isAssignableFrom(type)) {
                violations.add(type.getName());
            }
        }

        assertThat(violations)
                .as("领域异常必须继承 DomainException（AGENTS §4.3）")
                .isEmpty();
    }

    /**
     * AGENTS §2：application 不得依赖 infrastructure；§10：application 不得出现 MyBatis-Plus API。
     */
    @Test
    void application_should_not_reference_infrastructure_or_mybatis_plus() {
        List<String> violations = new ArrayList<>();

        for (Class<?> type : scannedClasses()) {
            if (!type.getName().startsWith(BASE_PACKAGE + ".application.")) {
                continue;
            }

            if (isForbidden(type.getName())) {
                violations.add(type.getName());
            }
            for (Field field : type.getDeclaredFields()) {
                collectForbiddenType(type, field.getType(), violations);
            }
            for (Method method : type.getDeclaredMethods()) {
                collectForbiddenType(type, method.getReturnType(), violations);
                for (Class<?> parameterType : method.getParameterTypes()) {
                    collectForbiddenType(type, parameterType, violations);
                }
            }
        }

        assertThat(violations)
                .as("application 不得依赖 infrastructure / MyBatis-Plus（AGENTS §2、§10）")
                .isEmpty();
    }

    private static void collectForbiddenType(Class<?> owner, Class<?> type, List<String> violations) {
        if (isForbidden(type.getName())) {
            violations.add(owner.getName() + " -> " + type.getName());
        }
    }

    private static boolean isForbidden(String typeName) {
        return typeName.startsWith(BASE_PACKAGE + ".infrastructure.")
                || typeName.startsWith("com.baomidou.");
    }

    private static boolean isController(Class<?> type) {
        return type.getName().startsWith(BASE_PACKAGE + ".interfaces.")
                && type.getSimpleName().endsWith("Controller");
    }

    private static boolean isCommandHandler(Class<?> type) {
        return type.getName().startsWith(BASE_PACKAGE + ".application.")
                && type.getName().contains(".command.")
                && type.getSimpleName().endsWith("Handler");
    }

    /**
     * 扫描 com.example.erp 下全部可实例化类（不含接口、抽象类）。
     */
    private static List<Class<?>> scannedClasses() {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*")));

        ClassLoader classLoader = ArchitectureTest.class.getClassLoader();
        List<Class<?>> classes = new ArrayList<>();
        for (BeanDefinition candidate : scanner.findCandidateComponents(BASE_PACKAGE)) {
            classes.add(loadClass(candidate.getBeanClassName(), classLoader));
        }
        return classes;
    }

    private static Class<?> loadClass(String className, ClassLoader classLoader) {
        try {
            return Class.forName(className, false, classLoader);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("无法加载架构测试目标类：" + className, e);
        }
    }
}
