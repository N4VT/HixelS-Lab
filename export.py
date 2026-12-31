import torch, urllib.request, torch.nn as nn, torch.nn.functional as F
urllib.request.urlretrieve("https://github.com/xinntao/Real-ESRGAN/releases/download/v0.2.5.0/realesr-animevideov3.pth","m.pth")
class Net(nn.Module):
    def __init__(s):
        super().__init__(); l=[nn.Conv2d(3,64,3,1,1),nn.PReLU(64)]
        for _ in range(16): l+=[nn.Conv2d(64,64,3,1,1),nn.PReLU(64)]
        l.append(nn.Conv2d(64,48,3,1,1)); s.body=nn.ModuleList(l)
    def forward(s,x):
        y=x
        for m in s.body: y=m(y)
        return F.pixel_shuffle(y,4)+F.interpolate(x,scale_factor=4,mode="nearest")
n=Net(); n.load_state_dict(torch.load("m.pth",map_location="cpu")["params"]); n.eval()
torch.onnx.export(n,torch.zeros(1,3,128,128),"app/src/main/assets/realesrgan_x4.onnx",opset_version=17,input_names=["x"],dynamo=False)
