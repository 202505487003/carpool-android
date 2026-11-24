-- v2.4 密码登录 / 忘记密码 / 换绑手机号
-- 在 Supabase → SQL Editor 整段执行，看到 Success. No rows returned 即可

alter table appuser add column if not exists password text;

-- 已有账号（userId 5 / 7 等）默认密码为 123456，存的是它的 SHA-256 值，登录后请改掉
update appuser
set password = '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92'
where password is null or password = '';

-- 说明：
-- 1）密码由手机端做 SHA-256 后再上传，数据库里不存明文；
-- 2）学号唯一性由客户端在注册时先查一次再拦，没有加唯一索引，
--    避免库里已有重复学号时整段 SQL 执行失败；
-- 3）换绑手机号只改 appuser.phone，学号不变，历史行程/申请/评价都不受影响。
