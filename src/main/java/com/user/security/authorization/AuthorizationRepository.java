package com.user.security.authorization;

import com.user.tenant.entity.OrganizationMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface AuthorizationRepository extends JpaRepository<OrganizationMembership, UUID> {

    @Query(value = """
            SELECT EXISTS (
                SELECT 1
                FROM organizations o
                WHERE o.id = :organizationId
                  AND o.status = 'ACTIVE'

                  AND EXISTS (
                      SELECT 1
                      FROM organization_memberships om
                      WHERE om.organization_id = o.id
                        AND om.user_id = :userId
                        AND om.status = 'ACTIVE'

                        AND EXISTS (
                            SELECT 1
                            FROM membership_roles mr
                            WHERE mr.organization_id = om.organization_id
                              AND mr.membership_id = om.id
                              AND (
                                  mr.expires_at IS NULL
                                  OR mr.expires_at > :now
                              )

                              AND EXISTS (
                                  SELECT 1
                                  FROM organization_roles r
                                  WHERE r.id = mr.role_id
                                    AND r.organization_id = om.organization_id

                                    AND EXISTS (
                                        SELECT 1
                                        FROM role_permissions rp
                                        INNER JOIN permissions p
                                            ON p.id = rp.permission_id
                                        WHERE rp.organization_id = r.organization_id
                                          AND rp.role_id = r.id
                                          AND p.code = :permissionCode
                                    )
                              )
                        )
                  )
            )
            """, nativeQuery = true)
    boolean existsPermissionForUser(
            @Param("userId") UUID userId,
            @Param("organizationId") UUID organizationId,
            @Param("permissionCode") String permissionCode,
            @Param("now") Instant now
    );
}
