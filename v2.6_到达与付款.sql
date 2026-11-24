-- v2.6 到达确认 + 分摊费用 + 收付款状态
-- 在 Supabase → SQL Editor 整段粘贴执行，看到 Success. No rows returned 即可

-- trip：人均分摊金额、到达时间（status 新增取值 'arrived'）
alter table trip add column if not exists price numeric(10,2);
alter table trip add column if not exists arrived_time text;

-- booking：付款状态 unpaid / reminded / declared / paid，以及应付金额
alter table booking add column if not exists pay_status text default 'unpaid';
alter table booking add column if not exists pay_amount numeric(10,2);

-- 说明：
-- 这版只做「记账 + 提醒 + 确认」，不接微信/支付宝，钱在线下自己转；
-- 发起人点「提醒付款」=> reminded；乘客点「我已转账」=> declared；发起人点「确认收款」=> paid。
