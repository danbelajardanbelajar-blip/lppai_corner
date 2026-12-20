import re

with open('favicon.ico', 'r') as f:
    svg = f.read()

paths = re.findall(r'<path.*?fill="(#.*?)".*?d="(.*?)".*?/>', svg)

vector = f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="2716"
    android:viewportHeight="2640">
'''

for fill, d in paths:
    vector += f'    <path android:fillColor="{fill}" android:pathData="{d}"/>\n'

vector += '</vector>'

with open('app/src/main/res/drawable/ic_launcher_foreground.xml', 'w') as f:
    f.write(vector)

print("Created ic_launcher_foreground.xml")
