package com.datastraw.roster.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Password policy for fields that set a new password. Requires 8-100
 * characters including at least one uppercase letter, one lowercase letter,
 * one digit and one special character. Null values are considered valid so
 * required-ness stays the job of {@link jakarta.validation.constraints.NotBlank};
 * this constraint is not applied to login passwords.
 */
@Documented
@Constraint(validatedBy = PasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {
    String message() default "Password must be 8-100 characters and include an uppercase letter, "
            + "a lowercase letter, a number and a special character";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
