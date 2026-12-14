package com.hjyp.onetable.generator;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.rules.DbColumnType;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.VelocityTemplateEngine;
import com.baomidou.mybatisplus.generator.model.ClassAnnotationAttributes;
import com.hjyp.onetable.infrastructure.entity.BaseEntity;
import org.apache.ibatis.type.JdbcType;

import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * MyBatis-Plus 代码生成器（逆向工程）。
 * <p>
 * 原理：连 MySQL 读表结构 → 反向生成 entity / mapper / mapper.xml / service / serviceImpl / controller。
 * 所以<b>必须先执行 docs/sql 下的建表 SQL</b>，再跑本类。
 * <p>
 * 使用方式：IDEA 里直接右键 run main()（工作目录设为项目根 one-table），或用
 * {@code mvn -pl one-table-infrastructure -am test -Dtest=CodeGenerator}。
 * <p>
 * 生成物对齐本项目约定：
 * <ul>
 *   <li>实体继承 {@link BaseEntity}，公共列 id/create_time/update_time/version 不重复生成；</li>
 *   <li>@Data + @EqualsAndHashCode(callSuper = true)（默认模板不给这俩，需显式声明）；</li>
 *   <li>字段注释取自表字段 COMMENT；下划线转驼峰；TINYINT → Integer（跟现有 status 类型一致）；</li>
 *   <li>mapper 落在 **.mapper 包（启动类 @MapperScan 通配已覆盖），XML 落到 resources/mapper；</li>
 *   <li>不覆盖已有文件（fileOverride 默认 false），重复生成不会冲掉手写逻辑。</li>
 * </ul>
 */
public class CodeGenerator {

    /** 改成你本机实际的数据库连接；库名与 application-dev.yaml 保持一致 */
    private static final String URL = "jdbc:mysql://localhost:3306/one_table"
            + "?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai"
            + "&allowPublicKeyRetrieval=true&useSSL=false"
            + "&remarks=true&useInformationSchema=true"; // 这两个参数让生成器读得到表/字段注释
    private static final String USERNAME = "onetable";
    private static final String PASSWORD = "zzzyyy";

    /** 生成到哪个业务模块：one-table-wx 或 one-table-web */
    private static final String MODULE = "wx";
    /** 该模块的业务包根：实体会生成到 com.hjyp.onetable.module.wx.entity */
    private static final String MODULE_PACKAGE = "com.hjyp.onetable.module.wx";

    /** 要生成的表名；留空数组则生成全库所有表 */
    private static final String[] TABLES = {};
    /** 表名前缀过滤（生成类名时去掉），本项目表名无统一前缀，留空即可 */
    private static final String[] TABLE_PREFIX = {};

    public static void main(String[] args) {
        // 多模块项目：以项目根为基准拼输出路径（IDEA 里把 Working directory 设为项目根）
        String projectRoot = System.getProperty("user.dir");
        String moduleJava = Paths.get(projectRoot, "one-table-" + MODULE, "src/main/java").toString();
        String moduleXml = Paths.get(projectRoot, "one-table-" + MODULE, "src/main/resources/mapper").toString();

        Map<OutputFile, String> pathInfo = new HashMap<>();
        pathInfo.put(OutputFile.xml, moduleXml);

        FastAutoGenerator.create(URL, USERNAME, PASSWORD)

                .globalConfig(builder -> builder
                        .author("hjyp")
                        .outputDir(moduleJava)
                        .commentDate("yyyy-MM-dd")
                        .disableOpenDir())   // 生成完不弹资源管理器窗口

                .dataSourceConfig(builder -> builder
                        // 默认元数据方式下 TINYINT(1) 会被转成 Boolean/Byte，
                        // 统一改成 Integer，跟 BaseEntity 及现有 WxUser.status 对齐
                        .typeConvertHandler((globalConfig, typeRegistry, metaInfo) ->
                                metaInfo.getJdbcType() == JdbcType.TINYINT
                                        ? DbColumnType.INTEGER
                                        : typeRegistry.getColumnType(metaInfo)))

                .packageConfig(builder -> builder
                        .parent(MODULE_PACKAGE)
                        .entity("entity")
                        .mapper("mapper")
                        .service("service")
                        .serviceImpl("service.impl")
                        .controller("controller")
                        .pathInfo(pathInfo))

                .strategyConfig(builder -> builder
                        .addInclude(TABLES)
                        .addTablePrefix(TABLE_PREFIX)
                        .entityBuilder()
                            // enableLombok() 无参版只给 @Getter/@Setter/@ToString，
                            // 这里显式指定，生成 @Data + @EqualsAndHashCode(callSuper = true)
                            .enableLombok(
                                    new ClassAnnotationAttributes("@Data", "lombok.Data"),
                                    new ClassAnnotationAttributes("@EqualsAndHashCode(callSuper = true)",
                                            "lombok.EqualsAndHashCode"))
                            .superClass(BaseEntity.class)
                            .addSuperEntityColumns("id", "create_time", "update_time", "version")
                            .disableSerialVersionUID()          // 父类已有，子类不重复声明
                            .idType(IdType.ASSIGN_ID)          // 主键策略，跟全局配置一致
                            .naming(NamingStrategy.underline_to_camel)     // 表名下划线转驼峰（3.5.18+ 方法名为 naming）
                            .columnNaming(NamingStrategy.underline_to_camel) // 字段名下划线转驼峰
                        .mapperBuilder()
                            .formatMapperFileName("%sMapper")
                            .formatXmlFileName("%sMapper")
                        .serviceBuilder()
                            .formatServiceFileName("%sService")
                            .formatServiceImplFileName("%sServiceImpl")
                        .controllerBuilder()
                            .enableRestStyle()                 // 生成 @RestController
                            .formatFileName("%sController"))

                // Velocity 是默认引擎，这里显式声明仅为可读性
                .templateEngine(new VelocityTemplateEngine())
                .execute();

        System.out.println("代码生成完成 → " + moduleJava);
    }
}
