INSERT INTO users (admin,credits,friend_code,invited_friends,name,password_hash) 
    VALUES (false, 0,RANDOM_UUID(),0,'alice','$2a$10$PJ0fnf4wyaqTdatYODW5T.BuYjN2FqXu.iWx5k0BbUrhGWKyAOUZO');
INSERT INTO users (admin,credits,friend_code,invited_friends,name,password_hash) 
    VALUES (false, 0,RANDOM_UUID(),0,'bob','$2a$10$Th/m.9RLfT28Dh4xCBbJ5.AwlDGVOvHMSq6RKh6B7DORX1ZUi3fu2');

INSERT INTO note (owner_id,text) VALUES
    (1, 'Buy milk'),
    (2, 'FLAG{b0la_r34d_b0bs_n0t3}'),
    (2,'FLAG{sql1_0r_1_3qu4ls_1}'),
    (2,'FLAG{jwt_d3c0d3_1s_n0t_v3r1fy}'),
    (2,'FLAG{ssrf_th3_s3rv3r_4sks_f0r_m3}');