@echo off
rem Lanza el agregador (mini-backend) en su propia consola minimizada,
rem con log sin buffer que sobrevive a todo (leccion de la Fase 7).
cd /d C:\Devs\RutaUTPNative2
"C:\Users\Defar\AppData\Local\Temp\opencode\venv_glb\Scripts\python.exe" -u tools\agregador_vehiculos.py --cuenta-extra-demo > "C:\Users\Defar\AppData\Local\Temp\opencode\agregador.log" 2>&1
