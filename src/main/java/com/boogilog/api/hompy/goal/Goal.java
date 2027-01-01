package com.boogilog.api.hompy.goal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** 목표 (data 07 goals). progress는 0~100 */
@Entity
@Table(name = "goals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Goal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String title;

    private LocalDate dueDate;

    /** DB(MySQL)는 tinyint */
    @Column(nullable = false, columnDefinition = "tinyint")
    private Integer progress = 0;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Goal(Long userId, String title, LocalDate dueDate, Integer progress) {
        this.userId = userId;
        this.title = title;
        this.dueDate = dueDate;
        this.progress = progress == null ? 0 : progress;
    }

    /** null이면 그대로. clearDueDate=true면 마감일을 지운다 */
    public void update(String title, LocalDate dueDate, boolean clearDueDate, Integer progress) {
        if (title != null) {
            this.title = title;
        }
        if (clearDueDate) {
            this.dueDate = null;
        } else if (dueDate != null) {
            this.dueDate = dueDate;
        }
        if (progress != null) {
            this.progress = progress;
        }
    }
}
