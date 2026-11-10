-- ============================================================
-- 湘大同行 v1.6 · 拼车申请/候补功能所需的数据库改动
-- 用法：Supabase 项目 → 左侧 SQL Editor → New query → 全文粘贴 → Run
-- 执行成功会显示 "Success. No rows returned"，说明没有报错
-- 这一步同时解决你之前注册报 42501（insufficient_privilege）的问题
-- ============================================================

-- 1) 给已有两张表放行匿名读写（42501 的根因就是没有策略）
alter table public.appuser enable row level security;
drop policy if exists allow_anon_all on public.appuser;
create policy allow_anon_all on public.appuser
  for all to anon, authenticated
  using (true) with check (true);

alter table public.trip enable row level security;
drop policy if exists allow_anon_all on public.trip;
create policy allow_anon_all on public.trip
  for all to anon, authenticated
  using (true) with check (true);

-- 2) 新建拼车申请表 booking
create table if not exists public.booking (
  "bookingId"  bigserial primary key,
  "tripId"     bigint not null,
  "userId"     bigint not null,
  "contact"    text,
  "tripInfo"   text,
  "status"     text not null default 'pending',
  "createTime" timestamptz not null default now()
);

create index if not exists booking_trip_idx on public.booking ("tripId");
create index if not exists booking_user_idx on public.booking ("userId");

-- 3) 新表同样放行（否则申请会再报 42501）
alter table public.booking enable row level security;
drop policy if exists allow_anon_all on public.booking;
create policy allow_anon_all on public.booking
  for all to anon, authenticated
  using (true) with check (true);

-- 4) 自检：下面两句应该都能查出 0 行而不是报错
select count(*) as appuser_rows from public.appuser;
select count(*) as booking_rows from public.booking;

-- status 取值约定：pending 待确认 / waiting 候补中 / accepted 已同意
--                rejected 已拒绝 / cancelled 已取消
