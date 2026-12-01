-- v2.9 补齐 2.6 漏掉的列（到达与付款依赖它们，缺一列就会整套失败）
-- 在 Supabase → SQL Editor 整段粘贴执行，看到 Success. No rows returned 即可

-- 1) 到达时间
alter table trip add column if not exists arrived_time text;

-- 2) 付款状态与应付金额
alter table booking add column if not exists pay_status text default 'unpaid';
alter table booking add column if not exists pay_amount numeric(10,2);

-- 3) 历史申请补默认值，避免旧记录没有付款状态
update booking set pay_status = 'unpaid' where pay_status is null;

-- 4) 可选：把被「到点自动清理」误删的行程恢复回来（确认不是自己手动删的再执行）
-- update trip
--    set status = 'normal'
--  where status = 'deleted'
--    and to_timestamp(departTime, 'YYYY-MM-DD HH24:MI') >= now() - interval '3 days';

-- 核对：应能看到 arrived_time / pay_status / pay_amount
-- select column_name from information_schema.columns
--  where (table_name = 'trip' and column_name = 'arrived_time')
--     or (table_name = 'booking' and column_name in ('pay_status','pay_amount'));
