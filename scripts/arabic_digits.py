import sys
m = str.maketrans('0123456789', '٠١٢٣٤٥٦٧٨٩')
print(sys.argv[1].translate(m))
