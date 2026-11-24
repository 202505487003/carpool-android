-- v2.7 价格区间 + 到达后填实收金额
-- 在 Supabase → SQL Editor 整段粘贴执行，看到 Success. No rows returned 即可

alter table trip add column if not exists price_min numeric(10,2);
alter table trip add column if not exists price_max numeric(10,2);
alter table trip add column if not exists final_price numeric(10,2);

-- 说明：
-- 发布时只填 price_min / price_max（大概价格区间），不承诺具体金额；
-- 到达后发起人填 final_price（实际每人付多少），写入该趟已同意乘客的 booking.pay_amount 并置 reminded。
