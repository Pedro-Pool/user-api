ALTER TABLE user_sessions
    ADD CONSTRAINT ck_session_revocation_consistency
        CHECK (
            (revoked_at IS NULL AND revocation_reason IS NULL)
                OR
            (revoked_at IS NOT NULL AND revocation_reason IS NOT NULL)
            );

ALTER TABLE user_sessions
    ADD CONSTRAINT ck_session_last_seen
        CHECK (last_seen_at >= created_at);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM refresh_tokens
        GROUP BY session_id
        HAVING COUNT(DISTINCT family_id) > 1
    ) THEN
        RAISE EXCEPTION
            'A session cannot have multiple refresh token families';
END IF;
END;
$$;

ALTER TABLE user_sessions
    ADD COLUMN refresh_token_family_id UUID;

UPDATE user_sessions s
SET refresh_token_family_id = COALESCE(
        (
            SELECT rt.family_id
            FROM refresh_tokens rt
            WHERE rt.session_id = s.id
            ORDER BY rt.issued_at DESC, rt.id
        LIMIT 1
    ),
    gen_random_uuid()
);

ALTER TABLE user_sessions
    ALTER COLUMN refresh_token_family_id SET NOT NULL;

ALTER TABLE user_sessions
    ADD CONSTRAINT uq_session_id_refresh_family
        UNIQUE (id, refresh_token_family_id);


ALTER TABLE refresh_tokens
    ADD CONSTRAINT ck_refresh_token_not_self_replaced
        CHECK (
            replaced_by_token_id IS NULL
                OR replaced_by_token_id <> id
            );

ALTER TABLE refresh_tokens
DROP CONSTRAINT fk_refresh_tokens_replaced;

ALTER TABLE refresh_tokens
    ADD CONSTRAINT uq_refresh_token_identity
        UNIQUE (id, session_id, family_id);

ALTER TABLE refresh_tokens
    ADD CONSTRAINT fk_refresh_tokens_replaced_same_family
        FOREIGN KEY (replaced_by_token_id, session_id, family_id)
            REFERENCES refresh_tokens (id, session_id, family_id);

ALTER TABLE refresh_tokens
    ADD CONSTRAINT fk_refresh_token_session_family
        FOREIGN KEY (session_id, family_id)
            REFERENCES user_sessions (id, refresh_token_family_id);

CREATE UNIQUE INDEX uq_refresh_token_active_session
    ON refresh_tokens(session_id)
    WHERE consumed_at IS NULL
      AND revoked_at IS NULL;

CREATE UNIQUE INDEX uq_refresh_token_replaced_by
    ON refresh_tokens(replaced_by_token_id)
    WHERE replaced_by_token_id IS NOT NULL;

ALTER TABLE password_recovery_tokens
    ADD CONSTRAINT ck_recovery_token_state
        CHECK (
            NOT (
                used_at IS NOT NULL
                    AND revoked_at IS NOT NULL
                )
            );

ALTER TABLE email_verification_tokens
    ADD CONSTRAINT ck_email_verification_token_state
        CHECK (
            NOT (
                used_at IS NOT NULL
                    AND revoked_at IS NOT NULL
                )
            );

ALTER TABLE user_emails
    ADD CONSTRAINT uq_user_emails_id_user
        UNIQUE (id, user_id);


ALTER TABLE user_mfa_methods
    ADD CONSTRAINT ck_mfa_enabled_verified
        CHECK (
            NOT enabled OR verified_at IS NOT NULL
            );

ALTER TABLE user_mfa_methods
    ADD COLUMN last_used_step BIGINT;

ALTER TABLE user_mfa_methods
    ADD CONSTRAINT ck_mfa_last_used_step
        CHECK (
            last_used_step IS NULL OR last_used_step >= 0
            );

ALTER TABLE user_mfa_methods
    ADD CONSTRAINT fk_mfa_destination_email_user
        FOREIGN KEY (destination_email_id, user_id)
            REFERENCES user_emails (id, user_id);


ALTER TABLE user_mfa_methods
    ADD CONSTRAINT uq_mfa_method_id_user
        UNIQUE (id, user_id);

CREATE TABLE user_mfa_challenges (
     id UUID PRIMARY KEY,

     method_id UUID NOT NULL,
     user_id UUID NOT NULL,

     code_hash BYTEA NOT NULL,

     created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
     expires_at TIMESTAMPTZ NOT NULL,

     attempts INTEGER NOT NULL DEFAULT 0,

     used_at TIMESTAMPTZ,
     revoked_at TIMESTAMPTZ,

     CONSTRAINT fk_mfa_challenge_method
         FOREIGN KEY (method_id, user_id)
             REFERENCES user_mfa_methods (id, user_id)
             ON DELETE RESTRICT,

     CONSTRAINT ck_mfa_challenge_hash
         CHECK (octet_length(code_hash) = 32),

     CONSTRAINT ck_mfa_challenge_expiration
         CHECK (expires_at > created_at),

     CONSTRAINT ck_mfa_challenge_attempts
         CHECK (attempts BETWEEN 0 AND 5),

     CONSTRAINT ck_mfa_challenge_state
         CHECK (
             NOT (
                 used_at IS NOT NULL
                     AND revoked_at IS NOT NULL
                 )
             )
);

CREATE INDEX idx_mfa_challenge_user_expiration
    ON user_mfa_challenges(user_id, expires_at);

CREATE INDEX idx_mfa_challenge_method
    ON user_mfa_challenges(method_id);

CREATE INDEX idx_mfa_challenge_active
    ON user_mfa_challenges(method_id)
    WHERE used_at IS NULL
      AND revoked_at IS NULL;
