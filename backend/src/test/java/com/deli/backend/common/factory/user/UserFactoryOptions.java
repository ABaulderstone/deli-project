package com.deli.backend.common.factory.user;

import com.deli.backend.auth.Role;

public final class UserFactoryOptions {
    private final String email;
    private final String rawPassword;
    private final String name;
    private final Role role;
    private final String recoveryEmail;
    private final boolean noRecoveryEmail;
    private final Boolean recoveryEmailVerified;
    private final Boolean active;
    private final Boolean invitePending;

    private UserFactoryOptions(Builder builder) {
        this.invitePending = builder.invitePending;
        this.email = builder.email;
        this.rawPassword = builder.rawPassword;
        this.name = builder.name;
        this.role = builder.role;
        this.recoveryEmail = builder.recoveryEmail;
        this.noRecoveryEmail = builder.noRecoveryEmail;
        this.recoveryEmailVerified = builder.recoveryEmailVerified;
        this.active = builder.active;
    }

    public String getEmail() {
        return email;
    }

    public String getRawPassword() {
        return rawPassword;
    }

    public String getName() {
        return name;
    }

    public Role getRole() {
        return role;
    }

    public String getRecoveryEmail() {
        return recoveryEmail;
    }

    public Boolean getRecoveryEmailVerified() {
        return recoveryEmailVerified;
    }

    public Boolean getActive() {
        return active;
    }

    public Boolean getInvitePending() {
        return invitePending;
    }

    public boolean isNoRecoveryEmail() {
        return noRecoveryEmail;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String email;
        private String rawPassword;
        private String name;
        private Role role;
        private String recoveryEmail;
        private boolean noRecoveryEmail;
        private Boolean recoveryEmailVerified;
        private Boolean active;
        private Boolean invitePending;

        public Builder email(String email) {
            this.email = email;
            return this;
        }

        public Builder rawPassword(String rawPassword) {
            this.rawPassword = rawPassword;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder role(Role role) {
            this.role = role;
            return this;
        }

        public Builder recoveryEmail(String recoveryEmail) {
            this.recoveryEmail = recoveryEmail;
            return this;
        }

        /** No recovery email at all (by default the user gets a random one). */
        public Builder noRecoveryEmail() {
            this.noRecoveryEmail = true;
            return this;
        }

        /** The recovery email has been confirmed. Default: false (unconfirmed). */
        public Builder recoveryEmailVerified(Boolean recoveryEmailVerified) {
            this.recoveryEmailVerified = recoveryEmailVerified;
            return this;
        }

        public Builder active(Boolean active) {
            this.active = active;
            return this;
        }

        /** Invited but no password chosen yet ({@code passwordSetAt} null). Default: false. */
        public Builder invitePending(Boolean invitePending) {
            this.invitePending = invitePending;
            return this;
        }

        public UserFactoryOptions build() {
            return new UserFactoryOptions(this);
        }
    }
}