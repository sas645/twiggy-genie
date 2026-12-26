-- The language Genie talks in. Everyone who was here before keeps English.
alter table users add column language varchar(10) default 'english' not null check (language in ('english', 'hinglish'));
