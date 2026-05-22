-- ============================================================
-- DemoItem：架构验证用演示表，验证完整 Controller→Service→Mapper 链路
-- 业务功能稳定后可删除：DROP TABLE demo_item;
-- ============================================================
CREATE TABLE IF NOT EXISTS demo_item (
    id          BIGINT          NOT NULL AUTO_INCREMENT                                       COMMENT '主键',
    name        VARCHAR(128)    NOT NULL DEFAULT ''                                           COMMENT '名称',
    status      TINYINT(4)      NOT NULL DEFAULT 0                                            COMMENT '状态：0待处理 1处理中 2完成',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)                         COMMENT '创建时间',
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    deleted     TINYINT(1)      NOT NULL DEFAULT 0                                            COMMENT '逻辑删除',
    PRIMARY KEY (id),
    INDEX idx_demo_item_status (status, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '架构验证用演示表';
