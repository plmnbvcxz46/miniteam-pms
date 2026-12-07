-- 缺陷、里程碑（阶段）、数据字典三块功能不做了，删掉对应的表和任务上的 milestone_id。
-- 这三块从来没有写过数据（没有接口、没有页面），删表不丢东西。

ALTER TABLE task DROP FOREIGN KEY fk_task_milestone_id;
ALTER TABLE task DROP INDEX idx_task_milestone;
ALTER TABLE task DROP COLUMN milestone_id;

DROP TABLE defect;
DROP TABLE milestone;
DROP TABLE sys_dict;
