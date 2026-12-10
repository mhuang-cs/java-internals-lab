package demo.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 组件标记注解（对应 Spring 的 @Component）。
 * <p>
 * 标注在类上，指示 {@link demo.core.MiniApplicationContext} 在包扫描阶段将该类识别为受容器托管的 Bean，
 * 并为其注册对应的 {@link demo.core.BeanDefinition}。
 * <ul>
 *   <li>{@code @Target(ElementType.TYPE)}：仅允许作用在类、接口或枚举等类型声明上。</li>
 *   <li>{@code @Retention(RetentionPolicy.RUNTIME)}：保留至运行期，确保容器可通过反射读取该注解。</li>
 * </ul>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {}
