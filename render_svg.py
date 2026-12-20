import cairosvg

try:
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xxxhdpi/ic_launcher.png', output_width=192, output_height=192)
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png', output_width=192, output_height=192)
    
    # smaller sizes
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xxhdpi/ic_launcher.png', output_width=144, output_height=144)
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png', output_width=144, output_height=144)
    
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xhdpi/ic_launcher.png', output_width=96, output_height=96)
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-xhdpi/ic_launcher_round.png', output_width=96, output_height=96)
    
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-hdpi/ic_launcher.png', output_width=72, output_height=72)
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-hdpi/ic_launcher_round.png', output_width=72, output_height=72)
    
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-mdpi/ic_launcher.png', output_width=48, output_height=48)
    cairosvg.svg2png(url='favicon.ico', write_to='app/src/main/res/mipmap-mdpi/ic_launcher_round.png', output_width=48, output_height=48)
    
    print("Success")
except Exception as e:
    print("Error:", e)
