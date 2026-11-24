-- v2.3 附近 · 即刻拼：给 trip 表补四个字段
-- 在 Supabase → SQL Editor 里整段粘贴执行，看到 Success. No rows returned 即可

alter table trip add column if not exists lat      double precision;
alter table trip add column if not exists lng      double precision;
alter table trip add column if not exists mode     text default 'normal';
alter table trip add column if not exists expireAt timestamptz;

create index if not exists trip_mode_idx on trip (mode);

-- 说明：
-- mode = 'normal'  普通预约行程（原来的发布方式，行为不变）
-- mode = 'instant' 即刻拼，15 分钟内有效，带经纬度，会出现在「附近」页
-- expireAt 只在 instant 时有值；为空表示不按时间失效
-- 四张表的 RLS 放行策略已存在，新增列不需要再建策略
