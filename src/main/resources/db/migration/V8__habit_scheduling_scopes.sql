alter table habit_schedule add column scheduled_time time;
alter table habit_schedule add column duration_minutes integer
    check (duration_minutes between 1 and 1440);

update habit_schedule
set scheduled_time = (select h.scheduled_time from habit h where h.id = habit_schedule.habit_id),
    duration_minutes = (select h.duration_minutes from habit h where h.id = habit_schedule.habit_id);

alter table habit_occurrence add column effective_date date;
alter table habit_occurrence add column schedule_exception boolean default false not null;
alter table habit_occurrence add column scheduled_time time;
alter table habit_occurrence add column duration_minutes integer
    check (duration_minutes between 1 and 1440);

update habit_occurrence set effective_date = occurrence_date;
alter table habit_occurrence alter column effective_date set not null;
alter table habit_occurrence add constraint uq_habit_occurrence_effective
    unique (habit_id, effective_date);
