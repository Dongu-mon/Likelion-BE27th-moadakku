package com.moadakku.product.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.product.enums.UserProductStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDate;

@Getter
@NoArgsConstructor
@Entity
@DynamicUpdate // 바뀐 컬럼만 저장한다. 상태를 바꾸는 동안 늘어난 사용 횟수를 덮어쓰지 않기 위해서다
@Table(name = "user_product")
public class UserProduct extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserProductStatus status = UserProductStatus.ACTIVE;

    @Column(nullable = false)
    private Integer quantity = 1;

    @Column(nullable = false, name = "usage_count")
    private Integer usageCount = 0;

    @Column(name = "last_used_date")
    private LocalDate lastUsedDate;

    @Column(nullable = false, name = "user_id")
    private Integer userId;

    @Column(nullable = false, name = "product_id")
    private Integer productId;

    public UserProduct(Integer userId, Integer productId) {
        this.userId = userId;
        this.productId = productId;
    }

    public void changeStatus(UserProductStatus status) {
        this.status = status;
    }
}
