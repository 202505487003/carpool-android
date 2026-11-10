-- ============================================================
-- 湘大同行 v1.7 · 信用评价 + 安全保障 所需的数据库改动
-- 用法：Supabase → SQL Editor → New query → 全文粘贴 → Run
-- 成功标志：最后两句 select 都能返回行数（不是红字报错）
-- 注意：v1.6 的建表脚本如果还没跑，请先跑 v1.6，再跑本脚本
-- ============================================================

-- 1) 行程增加「车辆信息」字段（发布时选填，详情页展示）
alter table public.trip add column if not exists "carInfo" text default '';

-- 2) 评价表：一条行程、一次评价、一个方向
create table if not exists public.review (
  "reviewId"   bigserial primary key,
  "tripId"     bigint not null,
  "fromUserId" bigint not null,
  "toUserId"   bigint not null,
  "score"      int    not null default 5,
  "tags"       text,
  "content"    text,
  "createTime" timestamptz not null default now()
);

create index if not exists review_to_idx on public.review ("toUserId");
create index if not exists review_trip_idx on public.review ("tripId");

-- 3) 放行匿名读写
alter table public.review enable row level security;
drop policy if exists allow_anon_all on public.review;
create policy allow_anon_all on public.review
  for all to anon, authenticated
  using (true) with check (true);

-- 4) 自检
select count(*) as review_rows from public.review;
select "carInfo" from public.trip limit 3;
