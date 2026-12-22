package com.br.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * crt_dt(생성일시) · frst_rgtr_id(최초등록자), mdfcn_dt(수정일시) · last_mdfr_id(최종수정자)를 갖는 표의 엔티티가 상속한다(DB 데이터 표준의 공통 열). 시각은 UTC Instant로 다룬다.
 * 등록자 · 수정자는 저장할 때 {@link Auditor}가 채운다. {@code @Modifying} 업데이트 쿼리는 여기를 거치지 않으니 쿼리에 직접 넣는다.
 */
@MappedSuperclass
public abstract class BaseTimeEntity {

    @CreationTimestamp
    @Column(name = "crt_dt", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "mdfcn_dt", nullable = false)
    private Instant updatedAt;

    @Column(name = "frst_rgtr_id", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @Column(name = "last_mdfr_id", nullable = false, length = 50)
    private String updatedBy;

    @PrePersist
    void fillCreatedBy() {
        createdBy = Auditor.current();
        updatedBy = createdBy;
    }

    @PreUpdate
    void fillUpdatedBy() {
        updatedBy = Auditor.current();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }
}
