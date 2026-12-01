"""HC-05 serial harness used for hardware-in-the-loop testing.

Usage:
    python tools/hc05_harness.py probe
    python tools/hc05_harness.py at AT+ROLE?
    python tools/hc05_harness.py sniff 30
    python tools/hc05_harness.py send "AT+VERSION?"
"""

from __future__ import annotations

import argparse
import sys
import time
from datetime import datetime

import serial

PORT = "COM7"
AT_BAUD = 9600
DATA_BAUD = 38400


def _stamp() -> str:
    return datetime.now().strftime("%H:%M:%S.%f")[:-3]


def open_port(baud: int = AT_BAUD) -> serial.Serial:
    port = serial.Serial(PORT, baud, timeout=0.2)
    port.reset_input_buffer()
    port.reset_output_buffer()
    return port


def at_cmd(port: serial.Serial, command: str, wait: float = 0.6) -> str:
    port.reset_input_buffer()
    port.write(command.encode("ascii") + b"\r\n")
    time.sleep(wait)
    chunks: list[bytes] = []
    while True:
        chunk = port.read(4096)
        if not chunk:
            break
        chunks.append(chunk)
        time.sleep(0.05)
    return b"".join(chunks).decode("utf-8", errors="replace").strip()


def probe() -> None:
    with open_port(AT_BAUD) as port:
        for command in (
            "AT",
            "AT+VERSION?",
            "AT+NAME?",
            "AT+ADDR?",
            "AT+ROLE?",
            "AT+CMODE?",
            "AT+UART?",
            "AT+PSWD?",
            "AT+STATE?",
            "AT+BOND?",
        ):
            print(f"{_stamp()} >>> {command}")
            print(f"{_stamp()} <<< {at_cmd(port, command)!r}")


def sniff(seconds: float, baud: int = DATA_BAUD) -> None:
    with open_port(baud) as port:
        print(f"{_stamp()} sniffing {PORT} @ {baud} for {seconds}s ...", flush=True)
        end = time.time() + seconds
        while time.time() < end:
            data = port.read(4096)
            if data:
                print(f"{_stamp()} RX hex={data.hex(' ')} repr={data!r}", flush=True)


def send(payload: str, baud: int = AT_BAUD) -> None:
    with open_port(baud) as port:
        port.write(payload.encode("ascii") + b"\r\n")
        print(f"{_stamp()} TX {payload!r}")
        time.sleep(0.8)
        print(f"{_stamp()} RX {port.read(4096)!r}")


def main() -> int:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("probe")
    at = sub.add_parser("at")
    at.add_argument("command")
    sn = sub.add_parser("sniff")
    sn.add_argument("seconds", type=float)
    sn.add_argument("--baud", type=int, default=DATA_BAUD)
    sd = sub.add_parser("send")
    sd.add_argument("payload")
    sd.add_argument("--baud", type=int, default=AT_BAUD)
    args = parser.parse_args()

    if args.action == "probe":
        probe()
    elif args.action == "at":
        with open_port(AT_BAUD) as port:
            print(at_cmd(port, args.command))
    elif args.action == "sniff":
        sniff(args.seconds, args.baud)
    elif args.action == "send":
        send(args.payload, args.baud)
    return 0


if __name__ == "__main__":
    sys.exit(main())
