package com.dyc.ooc.domain.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Data;

/**
 * 订单表
 * @TableName t_order
 */
@TableName(value ="t_order")
@Data
public class TOrder implements Serializable {
    /**
     * 订单ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 订单编号
     */
    private String orderNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 窗口ID
     */
    private Long windowId;

    /**
     * 秒杀活动ID（普通订单为NULL；唯一索引 uk_seckill_user 兜底一人一单）
     */
    private Long seckillActivityId;

    /**
     * 取餐号
     */
    private String pickupNo;

    /**
     * 取餐时间段
     */
    private String pickupTimeSlot;

    /**
     * 状态: 0-待支付 1-待制作 2-制作完成 3-已取餐 4-已取消
     */
    private Integer status;

    /**
     * 订单总金额
     */
    private BigDecimal totalAmount;

    /**
     * 支付方式: 目前只有 alipay（支付宝沙箱）；微信支付未接入，前后端均已移除该选项
     */
    private String paymentMethod;

    /**
     * 支付宝交易号 trade_no（对账/退款的依据；未发起支付或未支付成功时为NULL）
     * <p>
     * 由异步通知或主动查询确认支付成功后写入，是这笔订单在支付宝侧的唯一凭证。
     */
    private String alipayTradeNo;

    /**
     * 备注
     */
    private String remark;

    /**
     * 下单时间
     */
    private Date createTime;

    /**
     * 支付时间
     */
    private Date payTime;

    /**
     * 待支付结束时间（超时自动取消）
     */
    private Date payExpireTime;

    /**
     * 接单时间
     */
    private Date acceptTime;

    /**
     * 制作完成时间
     */
    private Date finishTime;

    /**
     * 取餐时间
     */
    private Date pickupTime;

    /**
     * 取消时间
     */
    private Date cancelTime;

    /**
     * 取消原因
     */
    private String cancelReason;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    @Override
    public boolean equals(Object that) {
        if (this == that) {
            return true;
        }
        if (that == null) {
            return false;
        }
        if (getClass() != that.getClass()) {
            return false;
        }
        TOrder other = (TOrder) that;
        return (this.getId() == null ? other.getId() == null : this.getId().equals(other.getId()))
            && (this.getOrderNo() == null ? other.getOrderNo() == null : this.getOrderNo().equals(other.getOrderNo()))
            && (this.getUserId() == null ? other.getUserId() == null : this.getUserId().equals(other.getUserId()))
            && (this.getWindowId() == null ? other.getWindowId() == null : this.getWindowId().equals(other.getWindowId()))
            && (this.getSeckillActivityId() == null ? other.getSeckillActivityId() == null : this.getSeckillActivityId().equals(other.getSeckillActivityId()))
            && (this.getPickupNo() == null ? other.getPickupNo() == null : this.getPickupNo().equals(other.getPickupNo()))
            && (this.getPickupTimeSlot() == null ? other.getPickupTimeSlot() == null : this.getPickupTimeSlot().equals(other.getPickupTimeSlot()))
            && (this.getStatus() == null ? other.getStatus() == null : this.getStatus().equals(other.getStatus()))
            && (this.getTotalAmount() == null ? other.getTotalAmount() == null : this.getTotalAmount().equals(other.getTotalAmount()))
            && (this.getPaymentMethod() == null ? other.getPaymentMethod() == null : this.getPaymentMethod().equals(other.getPaymentMethod()))
            && (this.getAlipayTradeNo() == null ? other.getAlipayTradeNo() == null : this.getAlipayTradeNo().equals(other.getAlipayTradeNo()))
            && (this.getRemark() == null ? other.getRemark() == null : this.getRemark().equals(other.getRemark()))
            && (this.getCreateTime() == null ? other.getCreateTime() == null : this.getCreateTime().equals(other.getCreateTime()))
            && (this.getPayTime() == null ? other.getPayTime() == null : this.getPayTime().equals(other.getPayTime()))
            && (this.getPayExpireTime() == null ? other.getPayExpireTime() == null : this.getPayExpireTime().equals(other.getPayExpireTime()))
            && (this.getAcceptTime() == null ? other.getAcceptTime() == null : this.getAcceptTime().equals(other.getAcceptTime()))
            && (this.getFinishTime() == null ? other.getFinishTime() == null : this.getFinishTime().equals(other.getFinishTime()))
            && (this.getPickupTime() == null ? other.getPickupTime() == null : this.getPickupTime().equals(other.getPickupTime()))
            && (this.getCancelTime() == null ? other.getCancelTime() == null : this.getCancelTime().equals(other.getCancelTime()))
            && (this.getCancelReason() == null ? other.getCancelReason() == null : this.getCancelReason().equals(other.getCancelReason()));
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((getId() == null) ? 0 : getId().hashCode());
        result = prime * result + ((getOrderNo() == null) ? 0 : getOrderNo().hashCode());
        result = prime * result + ((getUserId() == null) ? 0 : getUserId().hashCode());
        result = prime * result + ((getWindowId() == null) ? 0 : getWindowId().hashCode());
        result = prime * result + ((getSeckillActivityId() == null) ? 0 : getSeckillActivityId().hashCode());
        result = prime * result + ((getPickupNo() == null) ? 0 : getPickupNo().hashCode());
        result = prime * result + ((getPickupTimeSlot() == null) ? 0 : getPickupTimeSlot().hashCode());
        result = prime * result + ((getStatus() == null) ? 0 : getStatus().hashCode());
        result = prime * result + ((getTotalAmount() == null) ? 0 : getTotalAmount().hashCode());
        result = prime * result + ((getPaymentMethod() == null) ? 0 : getPaymentMethod().hashCode());
        result = prime * result + ((getAlipayTradeNo() == null) ? 0 : getAlipayTradeNo().hashCode());
        result = prime * result + ((getRemark() == null) ? 0 : getRemark().hashCode());
        result = prime * result + ((getCreateTime() == null) ? 0 : getCreateTime().hashCode());
        result = prime * result + ((getPayTime() == null) ? 0 : getPayTime().hashCode());
        result = prime * result + ((getPayExpireTime() == null) ? 0 : getPayExpireTime().hashCode());
        result = prime * result + ((getAcceptTime() == null) ? 0 : getAcceptTime().hashCode());
        result = prime * result + ((getFinishTime() == null) ? 0 : getFinishTime().hashCode());
        result = prime * result + ((getPickupTime() == null) ? 0 : getPickupTime().hashCode());
        result = prime * result + ((getCancelTime() == null) ? 0 : getCancelTime().hashCode());
        result = prime * result + ((getCancelReason() == null) ? 0 : getCancelReason().hashCode());
        return result;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", id=").append(id);
        sb.append(", orderNo=").append(orderNo);
        sb.append(", userId=").append(userId);
        sb.append(", windowId=").append(windowId);
        sb.append(", seckillActivityId=").append(seckillActivityId);
        sb.append(", pickupNo=").append(pickupNo);
        sb.append(", pickupTimeSlot=").append(pickupTimeSlot);
        sb.append(", status=").append(status);
        sb.append(", totalAmount=").append(totalAmount);
        sb.append(", paymentMethod=").append(paymentMethod);
        sb.append(", alipayTradeNo=").append(alipayTradeNo);
        sb.append(", remark=").append(remark);
        sb.append(", createTime=").append(createTime);
        sb.append(", payTime=").append(payTime);
        sb.append(", payExpireTime=").append(payExpireTime);
        sb.append(", acceptTime=").append(acceptTime);
        sb.append(", finishTime=").append(finishTime);
        sb.append(", pickupTime=").append(pickupTime);
        sb.append(", cancelTime=").append(cancelTime);
        sb.append(", cancelReason=").append(cancelReason);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}