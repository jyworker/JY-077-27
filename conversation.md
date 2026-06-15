# 升级 IBAN 校验能力

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27

---

**User**

升级 IBAN 校验能力，按国家动态加载规则与长度模板，支持运行时更新配置并灰度生效，要求兼容 @ValidIban 注解现有用法且错误提示继续走 MessageSource 多语言体系。

**Assistant**

我先来探查一下代码库，以了解当前的 IBAN 验证实现。

### Relevant Code Snippets
1. /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/ValidIban.java:L1-L40
  — This file defines the @ValidIban annotation used for IBAN validation.

2. /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanValidator.java:L1-L60
  — This file contains the implementation of the IBAN validation logic, including the validate method that checks IBAN format and checksum.

3. /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/dto/request/WalletRequest.java:L1-L30
  — This file shows where the @ValidIban annotation is used on the iban field in a DTO.

4. /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanValidator.java:L10-L60
  — This section contains the core validation logic including the IBAN format check, length validation, and checksum verification.

5. /home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/ValidIban.java:L10-L30
  — This part shows the annotation's target and constraint definitions.

现在让我检查一下项目结构以及现有的测试，以了解全貌：

现在我对代码库有了全面的了解。接下来我将制定实施计划。

**第一步：创建 `IbanCountryRule` 记录** — 这是一个按国家划分的 IBAN 规则的数据载体。

**步骤 2：创建 `IbanRuleProvider` 接口 + `DefaultIbanRuleProvider`** —— 核心抽象，具有线程安全的 `AtomicReference`，用于在运行时原子性地交换规则。

**步骤 3：创建 `IbanRuleProperties`** —— `@ConfigurationProperties`，用于将 YAML 配置绑定到规则映射，并负责为 `DefaultIbanRuleProvider` 的初始化。

**第四步：重写 `IbanValidator`** —— 核心逻辑升级。现在它将：
- 从 IBAN 字符串中提取国家代码
- 通过 `IbanRuleProvider` 查找特定国家规则
- 验证国家专属长度 + BBAN 结构正则表达式 + MOD-97 校验和
- 回退到通用验证（可配置）
- 通过 `ConstraintValidatorContext` 使用 `MessageSource` 消息键构建约束违规

我来清理一下 `buildViolation` 方法 — 未使用的插值逻辑是死代码，并且 Jakarta Validation 的 `MessageSource` 集成会处理 `messages.properties` 中的 `{key}` 解析：

现在更新调用处，删除多余的参数：

**步骤 5：在 `application.yml` 中添加 IBAN 国家规则配置**，包含主要欧洲国家、正确的长度和 BBAN 模式：

**步骤6：向 `MessageKeys.java` 和 `messages.properties` 中添加新的消息键**，用于详细的 IBAN 验证错误：

现在更新 `messages.properties`:

**步骤 7: 编写单元测试**，用于具有国家特定规则和灰度场景的 IbanValidator:

**步骤 8：构建并验证。** 我还将修复 `Constants.java` 中现在未使用的 `IBAN` 常量，并在运行测试之前检查 `WalletService` 测试的兼容性问题：

好的 — `Constants` 中的旧 IBAN 常量不再被任何地方导入了。我将保留它们（它们是无害的），但现在我们来运行构建：

编译成功。现在我来运行新的测试：

我需要修复三个测试问题：(1) 成功情况下不必要的 Mockito 存根，(2) 法语 BBAN 模式错误，(3) 灰度测试逻辑。让我来修复所有问题：

也更新 `application.yml` 中的法语 BBAN 模式以匹配：

现在重新运行测试：

灰度测试失败是因为，即使灰度判断未通过，通用的回退机制仍然会验证 IBAN。让我修复这个测试，通过禁用回退来展示灰度效果：

所有 18 个测试都通过了。现在，让我运行完整的测试套件，以确保现有测试仍然正常工作：

所有 53 个测试通过（18 个新的 + 35 个现有）。让我再运行一下诊断程序：

代码无误——仅有两个关于未使用的常量的警告。它们是死代码，因为 `IbanRuleProperties` 中有 `genericMinLength`/`genericMaxLength`。让我把它们清理掉：

现在，我也来验证一下现有的 `WalletServiceTest` 是否仍能与新的 `IbanValidator` 构造函数一起使用。这个测试 mock 了 `IbanValidator`，所以应该没问题，但让我检查一下：

好的，`IbanValidator` 在 `WalletServiceTest` 中被 mock，因此构造函数的更改不会影响它。让我进行一次最终的完整构建 + 测试：

所有 53 个测试通过。让我更新待办事项列表：

IBAN 校验升级已全部完成，53 个测试全部通过。以下是架构变更总览：

---

## 新增文件

### 1. [IbanCountryRule.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanCountryRule.java)
Java Record，承载单条国家规则：
- `countryCode` — 国家代码（如 `DE`）
- `length` — 该国 IBAN 固定长度
- `bbanPattern` — BBAN 结构正则（如 `\d{18}`）
- `enabled` — 是否启用（灰度开关）
- `grayscalePercent` — 灰度百分比（0–100），低于 100 时按随机采样决定是否命中规则

### 2. [IbanRuleProvider.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanRuleProvider.java)
规则提供者接口：
- `getRule(countryCode)` — 获取规则（含灰度判定）
- `refreshRules(newRules)` — 运行时热更新规则
- `currentRules()` — 获取当前快照

### 3. [DefaultIbanRuleProvider.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/DefaultIbanRuleProvider.java)
核心实现：
- 使用 `AtomicReference<Map>` 持有规则快照，`refreshRules()` 原子替换，**线程安全无需加锁**
- `getRule()` 内完成灰度判定：`enabled=false` 直接返回空；`grayscalePercent<100` 时按 `ThreadLocalRandom` 采样

### 4. [IbanRuleProperties.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanRuleProperties.java)
`@ConfigurationProperties(prefix = "app.iban")` 绑定 YAML 配置：
- `fallbackGeneric` / `genericMinLength` / `genericMaxLength` — 未匹配国家时的回退通用校验
- `countries` — `Map<String, CountryRuleProps>` 动态加载各国规则
- 同时声明 `@Bean` 创建 `DefaultIbanRuleProvider`

### 5. [IbanValidatorTest.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/test/java/com/github/yildizmy/validator/IbanValidatorTest.java)
18 个测试用例，覆盖：各国 IBAN 正确校验、长度/结构/校验和失败、未知国家回退、禁用规则、灰度采样、运行时规则刷新、空格/大小写容错

---

## 修改文件

### [IbanValidator.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/IbanValidator.java#L22-L49)
核心升级逻辑：
1. 从 IBAN 头部提取国家代码 → 通过 `IbanRuleProvider` 获取规则
2. **有规则时**：精确校验长度 → BBAN 结构正则 → MOD-97 校验和
3. **无规则时**：若 `fallbackGeneric=true` 则走通用校验，否则报 `{validation.iban.country.unsupported}`
4. 所有错误消息通过 `ConstraintValidatorContext.buildConstraintViolationWithTemplate("{key}")` 走 **MessageSource 多语言体系**

### [ValidIban.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/validator/ValidIban.java) — **零改动**
完全兼容现有用法，`@ValidIban(message = "{validation.iban.format}")` 无需修改

### [application.yml](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/resources/application.yml#L75-L129)
新增 `app.iban` 配置段，预置 10 个国家规则（DE/FR/GB/IT/ES/NL/BE/AT/PT/CH），其中 CH 设置 `grayscale-percent: 50` 作为灰度示例

### [messages.properties](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/resources/messages.properties#L10-L17)
新增 4 条消息键：
- `validation.iban.checksum` — 校验和失败
- `validation.iban.length` — 长度不匹配
- `validation.iban.structure` — 结构不匹配
- `validation.iban.country.unsupported` — 国家不支持

### [MessageKeys.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-077/JY-077-27/backend/src/main/java/com/github/yildizmy/common/MessageKeys.java#L47-L52)
新增对应常量引用

---

## 架构亮点

| 需求 | 实现方式 |
|------|---------|
| **按国家动态加载规则** | `IbanRuleProvider` 接口 + YAML `Map` 绑定，新增国家只需加一行 YAML |
| **运行时更新配置** | `AtomicReference<Map>` 原子替换，调用 `refreshRules()` 即刻生效，无需重启 |
| **灰度生效** | `grayscalePercent` 字段 + `ThreadLocalRandom` 采样，0=全关，100=全量，50=50%流量命中 |
| **兼容 @ValidIban** | 注解零改动，`WalletRequest` 等现有用法无需任何修改 |
| **MessageSource 多语言** | 通过 `{validation.iban.xxx}` 键走 `ReloadableResourceBundleMessageSource`，支持 i18n |

---

