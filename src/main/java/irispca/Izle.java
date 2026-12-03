package irispca;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * AOP'de "pointcut" görevini gören anotasyon.
 *
 * Bu anotasyon ile işaretlenen metodlar AopProxy tarafından yakalanır ve
 * etraflarında otomatik olarak şu işlemler yapılır:
 * zamanlama, veri doğrulama, loglama, hata yönetimi, performans ölçümü.
 */
@Retention(RetentionPolicy.RUNTIME)   // çalışma zamanında okunabilsin
@Target(ElementType.METHOD)           // sadece metodlara yazılabilir
public @interface Izle {

    /** Metod bu süreden (ms) uzun sürerse "yavaş metod" uyarısı loglanır. */
    long esikMs() default 500;

    /** true ise metoda gelen veri setinde eksik (NaN) değer olmamalıdır. */
    boolean temizVeri() default false;
}
