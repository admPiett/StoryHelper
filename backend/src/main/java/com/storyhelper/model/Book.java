package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("books")
public class Book {

    @Id
    private Long id;

    @Column("series_id")
    private Long seriesId;

    @Column("title")
    private String title;

    @Column("description")
    private String description;

    /** What the book is for in the series: free text shown on its overview. */
    @Column("purpose")
    private String purpose;

    @Column("order_number")
    private Integer orderNumber;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
