UPDATE user_settings
SET commission_rate = 0.000250
WHERE commission_rate = 0.000300;

UPDATE user_settings
SET stamp_duty_rate = 0.000500
WHERE stamp_duty_rate = 0.001000;

UPDATE user_settings
SET transfer_fee_rate = 0.000010
WHERE transfer_fee_rate = 0.000020;
