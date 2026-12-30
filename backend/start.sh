#!/bin/sh
until [ -f "$BLJADFLIX_CONFIG" ]; do
    echo "Warte auf $BLJADFLIX_CONFIG ..."
    sleep 10
done
exec uvicorn app_backend:app --host 0.0.0.0 --port 8000
