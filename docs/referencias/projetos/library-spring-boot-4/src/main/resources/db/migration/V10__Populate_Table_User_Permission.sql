-- João → ADMIN
INSERT INTO user_permission (id_user, id_permission)
SELECT u.id, p.id
FROM users u, permission p
WHERE u.user_name = 'joao.silva'
  AND p.description = 'ADMIN';

-- Maria → LIBRARIAN
INSERT INTO user_permission (id_user, id_permission)
SELECT u.id, p.id
FROM users u, permission p
WHERE u.user_name = 'maria.oliveira'
  AND p.description = 'LIBRARIAN';

-- Carlos → USER
INSERT INTO user_permission (id_user, id_permission)
SELECT u.id, p.id
FROM users u, permission p
WHERE u.user_name = 'carlos.souza'
  AND p.description = 'USER';

-- Ana → USER
INSERT INTO user_permission (id_user, id_permission)
SELECT u.id, p.id
FROM users u, permission p
WHERE u.user_name = 'ana.costa'
  AND p.description = 'USER';

-- Felipe → ADMIN
INSERT INTO user_permission (id_user, id_permission)
SELECT u.id, p.id
FROM users u, permission p
WHERE u.user_name = 'felipe.dowell'
  AND p.description = 'ADMIN';