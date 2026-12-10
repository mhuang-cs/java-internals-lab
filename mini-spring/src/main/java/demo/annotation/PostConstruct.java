package demo.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bean 初始化回调注解（对应 JSR-250 / Jakarta 的 @PostConstruct）。
 * <p>
 * 标注在无参初始化方法上；在 Bean 完成反射实例化与 {@code @Autowired} 属性注入之后、
 * {@link demo.core.BeanPostProcessor} 后置处理之前由容器自动触发执行。
 * <ul>
 *   <li>{@code @Target(ElementType.METHOD)}：仅允许作用在方法上。</li>
 *   <li>{@code @Retention(RetentionPolicy.RUNTIME)}：保留至运行期，供容器反射定位并调用。</li>
 * </ul>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PostConstruct {}
