package com.everhaven.i18n.autoconfigure;

import com.everhaven.core.id.IdGenerator;
import com.everhaven.i18n.runtime.I18nLocalePolicy;
import com.everhaven.i18n.runtime.LocalBaseLocalePolicy;
import com.everhaven.i18n.store.I18nStore;
import com.everhaven.i18n.store.JdbcI18nStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.time.Clock;
import java.util.Locale;

/**
 * 按显式 Owner 将当前服务既有 DataSource 和技术能力绑定到公共 JDBC Store。
 */
//@AutoConfiguration(afterName = {
//        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
//        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration"
//})
//@ConditionalOnProperty(prefix = "everhaven.i18n", name = "owner")
//@AutoConfiguration(afterName =
//        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
public class I18nJdbcAutoConfiguration {
//    private static final Map<String, String> TABLE_PREFIXES = Map.of(
//            "auth", "auth", "mdm", "mdm", "system", "system", "wms", "wms");

    /**
     * 只在显式 Owner 且宿主未提供 Store 时创建本地 JDBC 适配器。
     */
    @Bean
    @ConditionalOnProperty(
            prefix = "everhaven.i18n.jdbc",
            name = "enabled",
            havingValue = "true"
    )
    @ConditionalOnMissingBean(I18nStore.class)
    I18nStore i18nStore(DataSource dataSource,
                        PlatformTransactionManager transactionManager,
                        IdGenerator ids, Clock clock) {
//        String owner = environment.getProperty("mom.i18n.owner", "").toLowerCase(Locale.ROOT);
//        String prefix = TABLE_PREFIXES.get(owner);
//        if (prefix == null) {
//            throw new IllegalStateException("mom.i18n.owner 仅支持 auth、mdm、system 或 wms");
//        }
        if (!(transactionManager instanceof DataSourceTransactionManager manager)) {
            throw new IllegalStateException("I18n JDBC Store 要求宿主提供 DataSourceTransactionManager");
        }
        if (manager.getDataSource() != dataSource) {
            throw new IllegalStateException("I18n JDBC Store 与本地事务管理器必须使用同一 DataSource");
        }
        return new JdbcI18nStore(dataSource, ids::nextId, clock);
    }

    /**
     * 非 System  使用固定内部缺失译文兜底，不把它当作平台动态默认语言。
     */
    @Bean
    @ConditionalOnMissingBean(I18nLocalePolicy.class)
    I18nLocalePolicy i18nLocalePolicy() {
        return new LocalBaseLocalePolicy("zh-CN");
    }
}
