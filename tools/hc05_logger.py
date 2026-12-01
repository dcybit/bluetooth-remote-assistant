"""Continuously log bytes arriving from the HC-05 on COM7.

Run in background:
    python tools/hc05_logger.py tools/hc05_rx.log
Stop by creating tools/stop_hc05_logger (empty file).
"""

from __future__ import annotations

import sys
import time
from datetime import datetime
from pathlib import Path

import serial

PORT = "COM7"
BAUD = 9600
STOP_FLAG = Path(__file__).resolve().parent / "stop_hc05_logger"


def main() -> int:
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent / "hc05_rx.log"
    STOP_FLAG.unlink(missing_ok=True)
    port = serial.Serial(PORT, BAUD, timeout=0.2)
    port.reset_input_buffer()
    with target.open("w", encoding="utf-8") as out:
        stamp = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        out.write(f"# HC-05 RX logger started {stamp} on {PORT}@{BAUD}\n")
        out.flush()
        while not STOP_FLAG.exists():
            data = port.read(4096)
            if data:
                line = f"{datetime.now().strftime('%H:%M:%S.%f')[:-3]} RX hex={data.hex(' ')} repr={data!r}\n"
                out.write(line)
                out.flush()
            else:
                time.sleep(0.02)
        out.write("# stopped\n")
    port.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
