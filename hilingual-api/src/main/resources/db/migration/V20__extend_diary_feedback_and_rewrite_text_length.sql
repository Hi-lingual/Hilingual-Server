-- V20__extend_diary_feedback_and_rewrite_text_length.sql

ALTER TABLE diary_feedback
    ALTER COLUMN origin_phrase TYPE varchar(500),
    ALTER COLUMN rewrite_phrase TYPE varchar(500),
    ALTER COLUMN explanation TYPE varchar(500);

ALTER TABLE diary
    ALTER COLUMN rewrite_text TYPE varchar(3000);