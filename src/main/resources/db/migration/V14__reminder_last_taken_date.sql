-- 用药提醒：记录最近一次标记「已服」的日期（与当天相同则视为今日已服）
ALTER TABLE `reminder`
    ADD COLUMN `last_taken_date` DATE NULL COMMENT '最近一次标记已服的日期' AFTER `dosage`;
