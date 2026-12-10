package demo.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自动依赖注入注解（对应 Spring 的 @Autowired）。
 * <p>
 * 标注在成员变量上，容器在属性填充阶段会按字段类型（byType）查找匹配的 Bean 并通过反射完成注入。
 * <ul>
 *   <li>{@code @Target(ElementType.FIELD)}：仅允许作用在字段上。</li>
 *   <li>{@code @Retention(RetentionPolicy.RUNTIME)}：保留至运行期，供容器反射解析依赖关系。</li>
 * </ul>
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {}
