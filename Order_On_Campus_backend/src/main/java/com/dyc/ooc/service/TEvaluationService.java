package com.dyc.ooc.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dyc.ooc.domain.pojo.TEvaluation;
import com.baomidou.mybatisplus.extension.service.IService;
import com.dyc.ooc.domain.vo.EvaluationPageVO;
import com.dyc.ooc.domain.vo.EvaluationVO;

/**
* @author dyc
* @description 针对表【t_evaluation(评价表)】的数据库操作Service
* @createDate 2026-06-15 18:44:49
*/
public interface TEvaluationService extends IService<TEvaluation> {

    /**
     * 提交评价
     * @param userId 用户ID
     * @param orderId 订单ID
     * @param rating 评分
     * @param content 评价内容
     * @return 评价记录
     */
    TEvaluation submitEvaluation(Long userId, Long orderId, Integer rating, String content);

    /**
     * 获取窗口评价列表（含评分统计）
     * @param windowId 窗口ID
     * @param page 页码
     * @param size 每页条数
     * @return 评价分页VO
     */
    EvaluationPageVO getWindowEvaluations(Long windowId, int page, int size);

    /**
     * 回复评价（食堂管理员）
     * @param evaluationId 评价ID
     * @param reply 回复内容
     * @return 是否成功
     */
    boolean replyEvaluation(Long evaluationId, String reply);

    /**
     * 获取我的评价列表
     * @param userId 用户ID
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    Page<EvaluationVO> getMyEvaluations(Long userId, int page, int size);

    /**
     * 获取当前用户对指定订单的最新评价（含老板回复）
     * @param userId 用户ID
     * @param orderId 订单ID
     * @return 评价记录，未评价返回 null
     */
    TEvaluation getMyEvaluationByOrder(Long userId, Long orderId);

    /**
     * 提交窗口评价（无需订单，窗口级别评价）
     * @param userId 用户ID
     * @param windowId 窗口ID
     * @param rating 评分
     * @param content 评价内容
     * @return 评价记录
     */
    TEvaluation submitWindowReview(Long userId, Long windowId, Integer rating, String content);

    /**
     * 获取用户在指定窗口已完成但未评价的订单
     */
    java.util.List<java.util.Map<String, Object>> getMyCompletedOrdersForWindow(Long userId, Long windowId);

}
