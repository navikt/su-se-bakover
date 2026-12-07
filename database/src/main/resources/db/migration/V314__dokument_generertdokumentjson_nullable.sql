alter table dokument
alter column generertdokumentjson drop not null;

alter table dokument_skatt
alter column dokumentjson drop not null;
