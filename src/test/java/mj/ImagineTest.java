package mj;

import cn.hutool.core.date.StopWatch;
import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSON;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.github.novicezk.midjourney.ReturnCode;
import com.github.novicezk.midjourney.dto.SubmitChangeDTO;
import com.github.novicezk.midjourney.dto.SubmitImagineDTO;
import com.github.novicezk.midjourney.enums.TaskAction;
import com.github.novicezk.midjourney.enums.TaskStatus;
import com.github.novicezk.midjourney.result.SubmitResultVO;
import com.github.novicezk.midjourney.support.Task;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author: MJP
 * @time: 2024/5/20 下午3:11
 */
public class ImagineTest {
    public static final String BASE_URL = "http://47.89.241.94:26275";
    //提交成功代码
    public static final int[] SUBMIT_SUCCESS_CODE_ARRAY = {
            ReturnCode.SUCCESS,
            ReturnCode.EXISTED,
            ReturnCode.IN_QUEUE,
    };

    public static void main(String[] args) {
        StopWatch sw = new StopWatch();
        sw.start("imagine");

        //File img = new File("C:\\Users\\MJP\\Pictures\\bg\\002611-1677774371a94c.jpg");
        File img = null;
        SubmitResultVO imagineResult = imagine("a cute panda", img);
        if (!ArrayUtil.contains(SUBMIT_SUCCESS_CODE_ARRAY, imagineResult.getCode())) {
            System.err.println(imagineResult.getCode() + " -> " + imagineResult.getDescription());
            return;
        }
        String taskId = imagineResult.getResult();
        System.out.println("imagine任务已创建 -> " + taskId);

        try {
            Thread.sleep(25000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        Task imageTask = doFetch(taskId, 2000L);
        if (imageTask.getStatus() == TaskStatus.SUCCESS) {
            sw.stop();
            System.out.println("===thumbnail: \n" + imageTask.getImageUrl());
            sw.start("upscale");
            SubmitResultVO upscaleResult1 = upscale(taskId, 1);
            SubmitResultVO upscaleResult2 = upscale(taskId, 2);
            SubmitResultVO upscaleResult3 = upscale(taskId, 3);
            SubmitResultVO upscaleResult4 = upscale(taskId, 4);

            Task task1 = doFetch(upscaleResult1.getResult(), 500L);
            Task task2 = doFetch(upscaleResult2.getResult(), 500L);
            Task task3 = doFetch(upscaleResult3.getResult(), 500L);
            Task task4 = doFetch(upscaleResult4.getResult(), 500L);

            List<String> images = new ArrayList<>();
            if (task1.getStatus() == TaskStatus.SUCCESS) {
                images.add(task1.getImageUrl());
            }
            if (task2.getStatus() == TaskStatus.SUCCESS) {
                images.add(task2.getImageUrl());
            }
            if (task3.getStatus() == TaskStatus.SUCCESS) {
                images.add(task3.getImageUrl());
            }
            if (task4.getStatus() == TaskStatus.SUCCESS) {
                images.add(task4.getImageUrl());
            }
            System.out.println("===images:");
            images.forEach(System.out::println);
        }


        sw.stop();
        //System.out.println("耗时：" + sw.getTotalTimeMillis() + "ms");
        System.out.println(sw.prettyPrint(TimeUnit.MILLISECONDS));
    }


    private static SubmitResultVO imagine(String prompt, File img) {
        SubmitImagineDTO submitImagine = new SubmitImagineDTO();
        submitImagine.setPrompt(prompt);
        if (img != null && img.exists()) {
            String base64 = ImgUtil.toBase64DataUri(ImgUtil.read(img), FileUtil.extName(img));
            List<String> base64Array = new ArrayList<>();
            base64Array.add(base64);
            submitImagine.setBase64Array(base64Array);
        }

        String url = BASE_URL + "/mj/submit/imagine";
        HttpResponse response = HttpRequest.post(url)
                .body(JSONUtil.toJsonStr(submitImagine))
                .execute();
        printJson(response.body());
        SubmitResultVO imagineResult = JSONUtil.toBean(response.body(), SubmitResultVO.class);
        return imagineResult;
    }

    private static Task doFetch(String taskId, Long sleepMills) {
        while (true) {
            Task fetchResult = fetch(taskId);
            if (fetchResult.getStatus() == TaskStatus.SUCCESS) {
                //System.out.println("fetch完成 -> " + fetchResult.getImageUrl());
                return fetchResult;
            } else if (fetchResult.getStatus() == TaskStatus.FAILURE) {
                System.out.println(StrUtil.format("任务失败 -> {} {} ", fetchResult.getDescription()));
                return fetchResult;
            } else {
                try {
                    Thread.sleep(sleepMills);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                continue;
            }
        }
    }

    private static Task fetch(String taskId) {
        String url = BASE_URL + "/mj/task/{}/fetch";
        HttpResponse response = HttpRequest.get(StrUtil.format(url, taskId))
                .execute();
        printJson(response.body());
        Task fetchResult = JSONUtil.toBean(response.body(), Task.class);
        return fetchResult;
    }

    private static SubmitResultVO upscale(String taskId, Integer index) {
        String url = BASE_URL + "/mj/submit/change";
        SubmitChangeDTO submitChangeDTO = new SubmitChangeDTO();
        submitChangeDTO.setTaskId(taskId);
        submitChangeDTO.setAction(TaskAction.UPSCALE);
        submitChangeDTO.setIndex(index);
        HttpResponse response = HttpRequest.post(url)
                .body(JSONUtil.toJsonStr(submitChangeDTO))
                .execute();
        printJson(response.body());
        SubmitResultVO upscaleResult = JSONUtil.toBean(response.body(), SubmitResultVO.class);
        return upscaleResult;
    }

    private static void printJson(String json) {
        System.out.println(json);
        //System.out.println("=====\n" + JSONUtil.toJsonPrettyStr(json));
    }

}
