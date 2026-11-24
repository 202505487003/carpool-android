-- v2.5 验证码表：忘记密码用的 6 位验证码存在这里
-- 在 Supabase → SQL Editor 整段粘贴执行，看到 Success. No rows returned 即可

create table if not exists sms_code (
  id          bigserial primary key,
  phone       text not null,
  code        text not null,
  expire_ms   bigint not null,          -- 到期时间（毫秒时间戳），5 分钟有效
  used        boolean not null default false,
  create_time timestamptz not null default now()
);

create index if not exists sms_code_phone_idx on sms_code (phone);

-- 和管理员/匿名直连保持一致：表级放行，APP 用 publishable key 直接读写
alter table sms_code enable row level security;
drop policy if exists allow_anon_all on sms_code;
create policy allow_anon_all on sms_code for all to anon, authenticated
  using (true) with check (true);

-- 说明：这一版没有接短信网关（零预算），验证码生成后在 APP 里直接显示；
--       以后买了短信服务，只要把 HttpUtil 的 sendCodeTask 里“返回验证码”那段换成真正发送即可。
