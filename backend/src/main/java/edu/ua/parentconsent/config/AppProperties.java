package edu.ua.parentconsent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly typed application configuration bound from environment variables.
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Cors cors = new Cors();
    private Jwt jwt = new Jwt();
    private Crypto crypto = new Crypto();
    private Otp otp = new Otp();
    private Mail mail = new Mail();
    private Security security = new Security();
    private Bootstrap bootstrap = new Bootstrap();

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Crypto getCrypto() {
        return crypto;
    }

    public void setCrypto(Crypto crypto) {
        this.crypto = crypto;
    }

    public Otp getOtp() {
        return otp;
    }

    public void setOtp(Otp otp) {
        this.otp = otp;
    }

    public Mail getMail() {
        return mail;
    }

    public void setMail(Mail mail) {
        this.mail = mail;
    }

    public Security getSecurity() {
        return security;
    }

    public void setSecurity(Security security) {
        this.security = security;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public void setBootstrap(Bootstrap bootstrap) {
        this.bootstrap = bootstrap;
    }

    public static class Cors {
        private String allowedOrigins = "http://localhost:5173";

        public String getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(String allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 3600000L;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }

    public static class Crypto {
        private String aesKey;

        public String getAesKey() {
            return aesKey;
        }

        public void setAesKey(String aesKey) {
            this.aesKey = aesKey;
        }
    }

    public static class Otp {
        private String pepper;
        private int expirationMinutes = 5;
        private int maxAttempts = 5;
        private int resendCooldownSeconds = 60;

        public String getPepper() {
            return pepper;
        }

        public void setPepper(String pepper) {
            this.pepper = pepper;
        }

        public int getExpirationMinutes() {
            return expirationMinutes;
        }

        public void setExpirationMinutes(int expirationMinutes) {
            this.expirationMinutes = expirationMinutes;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public int getResendCooldownSeconds() {
            return resendCooldownSeconds;
        }

        public void setResendCooldownSeconds(int resendCooldownSeconds) {
            this.resendCooldownSeconds = resendCooldownSeconds;
        }
    }

    public static class Mail {
        private String from = "no-reply@ua.edu.ph";
        private String provider = "smtp";
        private String apiKey = "";

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }
    }

    public static class Security {
        private String universityEmailDomain = "ua.edu.ph";
        private int maxLoginAttempts = 5;
        private int loginLockMinutes = 15;
        private int authRateLimitPerMinute = 20;

        public String getUniversityEmailDomain() {
            return universityEmailDomain;
        }

        public void setUniversityEmailDomain(String universityEmailDomain) {
            this.universityEmailDomain = universityEmailDomain;
        }

        public int getMaxLoginAttempts() {
            return maxLoginAttempts;
        }

        public void setMaxLoginAttempts(int maxLoginAttempts) {
            this.maxLoginAttempts = maxLoginAttempts;
        }

        public int getLoginLockMinutes() {
            return loginLockMinutes;
        }

        public void setLoginLockMinutes(int loginLockMinutes) {
            this.loginLockMinutes = loginLockMinutes;
        }

        public int getAuthRateLimitPerMinute() {
            return authRateLimitPerMinute;
        }

        public void setAuthRateLimitPerMinute(int authRateLimitPerMinute) {
            this.authRateLimitPerMinute = authRateLimitPerMinute;
        }
    }

    public static class Bootstrap {
        private boolean enabled = false;
        private String directorName;
        private String directorEmail;
        private String directorPassword;
        private String presidentName;
        private String presidentEmail;
        private String presidentPassword;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getDirectorName() {
            return directorName;
        }

        public void setDirectorName(String directorName) {
            this.directorName = directorName;
        }

        public String getDirectorEmail() {
            return directorEmail;
        }

        public void setDirectorEmail(String directorEmail) {
            this.directorEmail = directorEmail;
        }

        public String getDirectorPassword() {
            return directorPassword;
        }

        public void setDirectorPassword(String directorPassword) {
            this.directorPassword = directorPassword;
        }

        public String getPresidentName() {
            return presidentName;
        }

        public void setPresidentName(String presidentName) {
            this.presidentName = presidentName;
        }

        public String getPresidentEmail() {
            return presidentEmail;
        }

        public void setPresidentEmail(String presidentEmail) {
            this.presidentEmail = presidentEmail;
        }

        public String getPresidentPassword() {
            return presidentPassword;
        }

        public void setPresidentPassword(String presidentPassword) {
            this.presidentPassword = presidentPassword;
        }
    }
}
