create table app_user
(
    id         uuid                        not null,
    email      varchar(255)                not null,
    created_at timestamp(6) with time zone not null,
    constraint pk_app_user primary key (id),
    constraint uq_app_user_email unique (email)
);

create table user_identity
(
    id            uuid                        not null,
    user_id       uuid                        not null,
    provider      varchar(255)                not null,
    subject       varchar(255)                not null,
    password_hash varchar(255),
    created_at    timestamp(6) with time zone not null,
    constraint pk_user_identity primary key (id),
    constraint uq_user_identity_provider_subject unique (provider, subject),
    constraint fk_user_identity_user foreign key (user_id) references app_user (id)
);

create index idx_user_identity_user_id on user_identity (user_id);

create table refresh_token
(
    id         uuid                        not null,
    user_id    uuid                        not null,
    family_id  uuid                        not null,
    token_hash varchar(255)                not null,
    created_at timestamp(6) with time zone not null,
    expires_at timestamp(6) with time zone not null,
    revoked_at timestamp(6) with time zone,
    constraint pk_refresh_token primary key (id),
    constraint uq_refresh_token_token_hash unique (token_hash),
    constraint fk_refresh_token_user foreign key (user_id) references app_user (id)
);

create index idx_refresh_token_family_id on refresh_token (family_id);
create index idx_refresh_token_user_id on refresh_token (user_id);

create table oauth_token
(
    id           uuid                        not null,
    courier      varchar(255)                not null,
    access_token text                        not null,
    expires_at   timestamp(6) with time zone not null,
    constraint pk_oauth_token primary key (id),
    constraint uq_oauth_token_courier unique (courier)
);

create table tracking
(
    id                 uuid not null,
    tracking_number    varchar(255),
    courier            varchar(255),
    status             varchar(255),
    status_detail      varchar(255),
    estimated_delivery timestamp(6) with time zone,
    last_location      varchar(255),
    last_updated       timestamp(6) with time zone,
    constraint pk_tracking primary key (id),
    constraint uq_tracking_courier_tracking_number unique (courier, tracking_number)
);

create table tracking_event
(
    id          uuid not null,
    tracking_id uuid,
    timestamp   timestamp(6) with time zone,
    courier     varchar(255),
    status      varchar(255),
    description varchar(255),
    location    varchar(255),
    event_code  varchar(255),
    constraint pk_tracking_event primary key (id),
    constraint fk_tracking_event_tracking foreign key (tracking_id) references tracking (id) on delete cascade
);

create index idx_tracking_event_tracking_id on tracking_event (tracking_id);

create table saved_parcel
(
    id              uuid                        not null,
    user_id         uuid                        not null,
    courier         varchar(255)                not null,
    tracking_number varchar(255)                not null,
    nickname        varchar(100),
    created_at      timestamp(6) with time zone not null,
    constraint pk_saved_parcel primary key (id),
    constraint uq_saved_parcel_user_courier_tracking_number unique (user_id, courier, tracking_number)
);
