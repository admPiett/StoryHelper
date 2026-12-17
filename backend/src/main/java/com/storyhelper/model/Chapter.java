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
@Table("chapters")
public class Chapter {

    @Id
    private Long id;

    @Column("book_id")
    private Long bookId;

    @Column("title")
    private String title;

    @Column("description")
    private String description;

    /** What the chapter is for in the story: free text shown on its overview. */
    @Column("purpose")
    private String purpose;

    @Column("order_number")
    private Integer orderNumber;

    /** A prelude comes before day 0 in story time; day 0 is the first chapter that isn't one. */
    @Column("is_prelude")
    private Boolean isPrelude = false;

    /** Day numbers on the series' timeline (see StoryDayService); both optional. */
    @Column("start_day")
    private Integer startDay;

    @Column("end_day")
    private Integer endDay;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
