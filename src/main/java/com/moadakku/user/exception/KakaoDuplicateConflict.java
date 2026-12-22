package com.moadakku.user.exception;

import java.sql.SQLException;

public final class KakaoDuplicateConflict {

    private KakaoDuplicateConflict() {
    }

    public static boolean matches(Throwable cause) {

        while (cause != null) {

            if (cause instanceof SQLException sqlException
                    && sqlException.getErrorCode() == 1062) {

                String message = sqlException.getMessage();

                if (message != null
                        && (message.contains("uk_user_login_id")
                        || message.contains("uk_user_email")
                        || message.contains("uk_user_nickname")
                        || message.contains("uk_kakao_link_account_social_user_id")
                        || message.contains("uk_kakao_link_account_user_id"))) {

                    return true;
                }
            }

            cause = cause.getCause();
        }

        return false;
    }
}