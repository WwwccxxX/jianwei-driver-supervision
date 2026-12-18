"""只读检查项目随附的 PyTorch 参数名、张量尺寸。不反序列化或加载模型。
用法：python verify_weights.py <含 inference-service 的目录>
"""
from pathlib import Path
from zipfile import ZipFile
from pickletools import genops
import sys

project = Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[2]/"project"
folder = project/"inference-service/assets/weights/emotion"

def tensor_shapes(path):
    if path.suffix == ".pth":
        with ZipFile(path) as bundle:
            ops=list(genops(bundle.read(next(k for k in bundle.namelist() if k.endswith("/data.pkl")))))
    else:
        with path.open("rb") as fh:
            for _ in range(4):
                ops=list(genops(fh))
    shapes={}
    for i,(op,key,_) in enumerate(ops):
        if op.name != "BINUNICODE" or not key.endswith(("weight","bias","running_mean","running_var","num_batches_tracked")):
            continue
        for j in range(i+1,min(i+32,len(ops))):
            if ops[j][0].name=="BINPERSID":
                break
        else:
            continue
        # 紧接存储标识的偏移量，之后是尺寸元组。
        if ops[j+1][1]!=0:
            raise ValueError("意外的存储偏移")
        dims=[]
        for x,v,_ in ops[j+2:j+10]:
            if x.name.endswith("TUPLE") or x.name.startswith("TUPLE"):
                break
            if x.name.startswith("BININT"):
                dims.append(v)
            elif x.name!="MARK":
                raise ValueError(f"未识别的尺寸操作 {x.name}")
        shapes[key.removeprefix("module.")]=tuple(dims)
    return shapes

def base_shapes():
    # 逐层列出 EfficientFace、局部特征分支及训练版通道和空间注意力的形状。
    d={}
    def conv(name,in_ch,out_ch,k=1,bias=False):
        d[name+".weight"]=(out_ch,in_ch,k,k)
        if bias: d[name+".bias"]=(out_ch,)
    def bn(name,ch):
        for param in ("weight","bias","running_mean","running_var"):
            d[name+"."+param]=(ch,)
        d[name+".num_batches_tracked"]=()
    def fc(name,inp,out):
        d[name+".weight"]=(out,inp)
        d[name+".bias"]=(out,)
    conv("conv1.0",3,29,3)
    bn("conv1.1",29)
    for idx,(repeat,inp,out) in enumerate([(4,29,116),(8,116,232),(4,232,464)],start=2):
        half=out//2
        for n in range(repeat):
            stem=f"stage{idx}.{n}."
            if n==0:
                conv(stem+"branch1.0",1,inp,3)
                bn(stem+"branch1.1",inp)
                conv(stem+"branch1.2",inp,half)
                bn(stem+"branch1.3",half)
            conv(stem+"branch2.0",inp if n==0 else half,half)
            bn(stem+"branch2.1",half)
            conv(stem+"branch2.3",1,half,3)
            bn(stem+"branch2.4",half)
            conv(stem+"branch2.5",half,half)
            bn(stem+"branch2.6",half)
    for i in range(1,5):
        for j in [1,2]:
            conv(f"local.conv{i}_{j}",1,116,3)
            bn(f"local.bn{i}_{j}",116)
    c="modulator.channel_att.gate_c.gate_c_"
    s="modulator.spatial_att.gate_s.gate_s_"
    fc(c+"fc_0",116,7)
    bn(c+"bn_1",7)
    fc(c+"fc_final",7,116)
    conv(s+"conv_reduce0",116,7,bias=True)
    bn(s+"bn_reduce0",7)
    for i in range(2):
        conv(s+f"conv_di_{i}",7,7,3,True)
        bn(s+f"bn_di_{i}",7)
    conv(s+"conv_final",7,1,bias=True)
    conv("conv5.0",464,1024)
    bn("conv5.1",1024)
    fc("fc",1024,7)
    return d

def combo_shapes():
    d={}
    for name,shape in base_shapes().items():
        if name.startswith("fc."):continue
        if name.startswith("conv1."):
            d["backbone_features.0."+name[6:]]=shape
        else:
            d["backbone_features.2.0."+name]=shape
    d.update({"cbam.channel_mlp.0.weight":(64,1024,1,1), "cbam.channel_mlp.2.weight":(1024,64,1,1),
              "cbam.spatial_conv.weight":(1,2,7,7),"token_proj.weight":(256,1024,1,1),"norm.weight":(256,),"norm.bias":(256,),
              "cls_head.0.weight":(128,256),"cls_head.0.bias":(128,),"cls_head.3.weight":(7,128),"cls_head.3.bias":(7,)})
    for n in range(2):
        prefix=f"transformer.layers.{n}."
        for key,out,inp in [("self_attn.in_proj_",768,256),("self_attn.out_proj.",256,256),
                            ("linear1.",1024,256),("linear2.",256,1024),("norm1.",256,0),("norm2.",256,0)]:
            d[prefix+key+"weight"]=(out,inp) if inp else (out,)
            d[prefix+key+"bias"]=(out,)
    return d

for name,expected in [("EfficientFace_Trained_on_RAFDB.pth.tar",base_shapes()),("efficientface_vit_cbam_distill_best3.pth",combo_shapes())]:
    actual=tensor_shapes(folder/name)
    mismatches=[(k,expected.get(k),actual.get(k)) for k in sorted(set(expected)|set(actual)) if expected.get(k)!=actual.get(k)]
    print(name,"expected",len(expected),"actual",len(actual),"mismatch",len(mismatches))
    if mismatches:
        print(mismatches[:12])
        raise SystemExit(1)
