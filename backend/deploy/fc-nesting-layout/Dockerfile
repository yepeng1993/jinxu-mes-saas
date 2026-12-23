# 可选：以「自定义容器」方式部署到阿里云 FC 时使用。
# 排样耗时随零件数增长，单次任务可能数十秒，故 gunicorn 超时放宽到 120s。
# 任务状态存 Redis（多 worker / 多副本共享）；未配置 REDIS_HOST 时回退进程内字典（建议仅 1 worker）。
FROM python:3.11-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY handler.py .
EXPOSE 9000
CMD ["sh", "-c", "gunicorn -w ${WEB_CONCURRENCY:-4} --threads 4 --timeout 120 -b 0.0.0.0:9000 handler:handler"]
