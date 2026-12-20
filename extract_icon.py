from PIL import Image
import os

try:
    img = Image.open('favicon.ico')
    img.save('ic_launcher.png')
    print("Success: Saved ic_launcher.png")
except Exception as e:
    print("Error:", e)
