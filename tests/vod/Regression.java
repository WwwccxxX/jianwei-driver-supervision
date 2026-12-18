package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.config.VodProperties;
import com.tencentcloudapi.vod.v20180717.VodClient;
import com.tencentcloudapi.vod.v20180717.models.MediaBasicInfo;
import com.tencentcloudapi.vod.v20180717.models.MediaInfo;
import java.util.Map;

public class Regression {
    static final VodProperties config = new VodProperties();
    static final VodRecordingServiceImpl service = new VodRecordingServiceImpl(config);
    static final String start="2026-10-19 10:00:00", end="2026-10-19 10:05:00";
    static int count;
    static void check(String name,boolean condition) {
        if (!condition) throw new AssertionError(name);
        System.out.printf("C%02d\t%s\tPASS%n",++count,name);
    }
    static MediaInfo media(String file,String name,String created) {
        MediaBasicInfo basic=new MediaBasicInfo();
        basic.setName(name); basic.setCreateTime(created); basic.setMediaUrl("/"+file);
        MediaInfo result=new MediaInfo();result.setFileId(file);result.setBasicInfo(basic);return result;
    }
    static Map<String,Object> find(String file,MediaInfo... items) {
        VodClient.search=null;VodClient.describe=null;VodClient.candidates=items;
        return service.resolveRecording(33L,12L,file,start,end);
    }
    static boolean missing(Map<String,Object> result) {
        return Boolean.FALSE.equals(result.get("matched")) && result.get("videoUrl")==null && result.get("fileId")==null;
    }
    public static void main(String[] args) {
        System.out.println("ID\tScenario\tResult");
        var other=media("other","123_driver","2026-10-19T02:01:00Z");
        var right=media("right","12_driver","2026-10-19T02:01:00Z");
        var repeated=media("reused","12_driver","2026-10-18T02:01:00Z");
        var match=find(null,other,repeated,right);
        check("room 12 excludes 123 and a prior trip, even when earlier in response",
            "/right".equals(match.get("videoUrl")) && "vod-room-time".equals(match.get("source")));
        check("Shanghai trip converted to UTC and room query restricted",
            "12_".equals(VodClient.search.getText()) && "2026-10-19T02:00:00Z".equals(VodClient.search.getStartTime())
            && "2026-10-19T02:05:00Z".equals(VodClient.search.getEndTime()));
        check("no unrelated first-video fallback",missing(find(null,other,repeated)));
        check("exact file ID can be later in the result", "/other".equals(find("other",right,other).get("videoUrl"))
            && "other".equals(VodClient.describe.getFileIds()[0]) && VodClient.search==null);
        check("missing explicit file cannot redirect to another room result",missing(find("missing",right)) && VodClient.search==null);
        check("different IDs equally plausible in one room and trip are ambiguous",
            missing(find(null,right,media("another","12_driver","2026-10-19 10:02:00"))));
        check("inclusive trip start, exclusive end",
            "first".equals(find(null,media("first","12_clip",start)).get("fileId"))
            && missing(find(null,media("later","12_clip",end))));
        check("bad and missing timestamps ignored",
            missing(find(null,media("bad-time","12_clip","bad"),media(" ","12_clip",""))));
        right.getBasicInfo().setMediaUrl(" ");
        check("blank URL ignored",missing(find(null,right)));
        right.getBasicInfo().setMediaUrl("/right");
        VodClient.total=4L;
        check("partial search result rejected",missing(find(null,right)));
        VodClient.total=null;VodClient.search=null;
        check("no room or incomplete bounds prevent search",
            missing(service.resolveRecording(33L,null,start,end)) && missing(service.resolveRecording(33L,12L,start,null))
            && missing(service.resolveRecording(33L,12L,end,start)) && VodClient.search==null);
        VodClient.fail=true;
        check("cloud error returns no media",missing(find(null,right)));
        config.enabled=false;
        check("disabled VOD skips all lookups",missing(find(null,right)) && VodClient.search==null && VodClient.describe==null);
    }
}
