INSERT INTO users (
    person_id,
    user_name,
    password,
    account_non_expired,
    account_non_locked,
    credentials_non_expired,
    enabled
)
VALUES
(1, 'joao.silva', '$2a$10$7QJ3F8Kz1Pq6Jb7G0YwZ.u9Hn3QmYp5H9sV8XcRzW0Yw7VQZ1vY2K', TRUE, TRUE, TRUE, TRUE),

(2, 'maria.oliveira', '$2a$10$7QJ3F8Kz1Pq6Jb7G0YwZ.u9Hn3QmYp5H9sV8XcRzW0Yw7VQZ1vY2K', TRUE, TRUE, TRUE, TRUE),

(3, 'carlos.souza', '$2a$10$7QJ3F8Kz1Pq6Jb7G0YwZ.u9Hn3QmYp5H9sV8XcRzW0Yw7VQZ1vY2K', TRUE, TRUE, TRUE, TRUE),

(4, 'ana.costa', '$2a$10$7QJ3F8Kz1Pq6Jb7G0YwZ.u9Hn3QmYp5H9sV8XcRzW0Yw7VQZ1vY2K', TRUE, TRUE, TRUE, TRUE),

(5, 'felipe.dowell', '$2a$10$ggY6QemLtXTV9z7pr0xKf.gdjhplcldE9iwo.IPIeCbvdRGM4UifC', TRUE, TRUE, TRUE, TRUE);