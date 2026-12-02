-- Every ISO 20022 message this service sends or receives, kept for audit and reconciliation.
-- No personal data in other tables' logs; the raw XML stays here only.
create table message_log (
    id            bigint generated always as identity primary key,
    direction     varchar(8)   not null check (direction in ('SENT', 'RECEIVED')),
    message_name  varchar(20)  not null,            -- e.g. pacs.008.001.13
    msg_id        varchar(35)  not null,            -- Nexus Message ID
    uetr          uuid,                             -- payment UUID, when the message has one
    created_at    timestamp with time zone default current_timestamp not null,
    xml           text         not null,
    unique (direction, msg_id)
);

create index message_log_uetr on message_log (uetr);
