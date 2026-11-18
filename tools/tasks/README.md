# 任务卡生成

- `tasks_data.py`：全部任务的数据（唯一来源）。改任务就改这里。
- `gen_tasks.py`：校验前置依赖与循环依赖，生成 `docs/tasks/<ID>.md` 和看板 `docs/tasks/README.md`。

```sh
python3 tools/tasks/gen_tasks.py docs/tasks
```

注意：重新生成会覆盖看板里的状态列；状态以 `/ds-status` 维护的记录为准。
