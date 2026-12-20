from svglib.svglib import svg2rlg
from reportlab.graphics import renderPM

try:
    drawing = svg2rlg("favicon.ico")
    renderPM.drawToFile(drawing, "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png", fmt="PNG")
    renderPM.drawToFile(drawing, "app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png", fmt="PNG")
    print("Success")
except Exception as e:
    print("Error:", e)
