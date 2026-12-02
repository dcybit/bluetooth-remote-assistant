"""HC-05 UART 侧监听器：捕获手机蓝牙发出的所有数据"""
import serial
import time
import sys
import signal

LOG_FILE = r"tools\hc05_rx_capture.log"

def main():
    print("[COM7 Listener] Opening COM7 @ 9600 baud, waiting for data...")
    print("[COM7 Listener] Start phone App and connect HC-05, then send commands!")
    sys.stdout.flush()

    ser = serial.Serial('COM7', 9600, timeout=1.0)
    log = open(LOG_FILE, 'a', encoding='utf-8')

    print(f"[COM7 Listener] Connected! Logging to {LOG_FILE}")
    print("=" * 60)
    sys.stdout.flush()

    while True:
        try:
            data = ser.read(4096)
            if data:
                ts = time.strftime("%H:%M:%S")
                hex_str = ' '.join(f'{b:02X}' for b in data)
                # 尝试文本解码
                try:
                    text_str = data.decode('utf-8', errors='replace')
                except:
                    text_str = ''

                line = f"[{ts}] RX {len(data)}B | HEX: {hex_str} | TEXT: {text_str!r}"
                print(line, flush=True)
                log.write(line + '\n')
                log.flush()
        except serial.SerialException as e:
            print(f"[COM7 Listener] Port closed: {e}")
            break
        except KeyboardInterrupt:
            break

    ser.close()
    log.close()
    print("[COM7 Listener] Stopped.")

if __name__ == '__main__':
    main()
