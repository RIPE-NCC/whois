package net.ripe.db.whois.common.concurrent;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Why a custom annotation:
 * <ul>
 *   <li>It replaces {@code javax.annotation.concurrent.Immutable} from JSR-305
 *       ({@code com.google.code.findbugs:jsr305}).</li>
 *   <li>{@code com.google.errorprone.annotations.Immutable} was not used: under the
 *       Error Prone compiler it requires deep immutability (all fields final and of
 *       immutable types). JAXB DTOs populated by reflection, do not meet that.</li>
 *   <li>Spring Framework has no general-purpose equivalent.
 *       {@code org.springframework.data.annotation.Immutable} is for persistence mapping
 *       and has different semantics.</li>
 * </ul>
 * <p>
 * Alternative: {@code net.jcip.annotations.Immutable} from
 * {@code com.github.stephenc.jcip:jcip-annotations} (Apache-2.0) has the same semantics.
 * It was not used, to avoid an extra dependency.
 * @see ThreadSafe
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Immutable {
}