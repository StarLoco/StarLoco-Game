---@class LegacyDialog
---@field id number|nil
---@field startQuestions number[]
---@field questions table<number, {responses:number[], text:string?, params:string?, condition:string?, ifFalse:string?}>
---@field responseActions table<number, {type:number, targets:number[]?, label:string?, rawArgs:string?}[]>
local LegacyDialog = {}
LegacyDialog.__index = LegacyDialog

---@alias LegacyDialogActionResult {nextQuestion:number?, closeDialog:boolean?}

---@type table<number, fun(self:LegacyDialog, npc:Npc, player:Player, action:table):LegacyDialogActionResult?>
local ACTION_HANDLERS = {}

local function registerHandler(actionType, fn)
    ACTION_HANDLERS[actionType] = fn
end

local function toNumber(value)
    if type(value) == "number" then
        return value
    end
    if type(value) == "string" then
        local numeric = tonumber(value)
        if numeric then
            return numeric
        end
    end
end

local function firstTarget(action, index)
    local targets = action.targets
    if not targets then
        return nil
    end
    return targets[index]
end

local function ensureHandled()
    return {}
end

local function parseQuestIds(action)
    if action.targets and #action.targets > 0 then
        return action.targets
    end
    if action.rawArgs and action.rawArgs ~= "" then
        local ids = {}
        for token in tostring(action.rawArgs):gmatch("%-?%d+") do
            table.insert(ids, tonumber(token))
        end
        return ids
    end
    return {}
end

local math_random = math.random

registerHandler(0, function(self, npc, player, action)
    local mapId = firstTarget(action, 1)
    local cellId = firstTarget(action, 2)
    if not mapId or not cellId then
        return ensureHandled()
    end
    player:teleport(mapId, cellId)
    return {closeDialog = true}
end)

registerHandler(-1, function(self, npc, player, action)
    player:openBank()
    return { closeDialog = true }
end)

registerHandler(-2, function(self, npc, player, action)
    if player:openGuildCreation() then
        return { closeDialog = true }
    end
    return ensureHandled()
end)

registerHandler(2, function(self, npc, player, action)
    local mapId = firstTarget(action, 1)
    local cellId = firstTarget(action, 2)
    local requiredMap = firstTarget(action, 3)
    if requiredMap and requiredMap ~= 0 and player:mapID() ~= requiredMap then
        return ensureHandled()
    end
    if not mapId or not cellId then
        return ensureHandled()
    end
    player:teleport(mapId, cellId)
    return {closeDialog = true}
end)

registerHandler(4, function(self, npc, player, action)
    local amount = firstTarget(action, 1) or toNumber(action.rawArgs)
    if not amount or amount == 0 then
        return ensureHandled()
    end
    player:modKamas(amount)
    return {}
end)

registerHandler(5, function(self, npc, player, action)
    local templateId = firstTarget(action, 1)
    local quantity = firstTarget(action, 2) or 1
    if not templateId or quantity == 0 then
        return ensureHandled()
    end
    if quantity > 0 then
        player:addItem(templateId, quantity)
    else
        player:consumeItem(templateId, -quantity)
    end
    return {}
end)

registerHandler(6, function(self, npc, player, action)
    local jobId = firstTarget(action, 1)
    if not jobId then
        return ensureHandled()
    end
    local requiredMap = firstTarget(action, 2)
    local successQuestion = firstTarget(action, 3)
    local failQuestion = firstTarget(action, 4)
    if requiredMap and requiredMap ~= 0 and player:mapID() ~= requiredMap then
        if failQuestion and failQuestion > 0 then
            return {nextQuestion = failQuestion}
        end
        return ensureHandled()
    end

    local learned = player:tryLearnJob(jobId)
    if learned then
        if successQuestion and successQuestion > 0 then
            return {nextQuestion = successQuestion}
        end
        return {}
    end

    if failQuestion and failQuestion > 0 then
        return {nextQuestion = failQuestion}
    end
    return {}
end)

registerHandler(13, function(self, npc, player, action)
    local maxLevel = firstTarget(action, 1)
    if maxLevel and maxLevel > 0 and player:level() > maxLevel then
        return ensureHandled()
    end
    player:resetStats(false)
    return {}
end)

registerHandler(14, function(self, npc, player, action)
    player:spellResetPanel()
    return {}
end)

registerHandler(7, function(self, npc, player, action)
    local mapId, cellId = player:savedPosition()
    if not mapId or mapId <= 0 or not cellId then
        return {}
    end
    player:teleport(mapId, cellId)
    return {closeDialog = true}
end)

registerHandler(9, function(self, npc, player, action)
    local spellId = firstTarget(action, 1)
    local requiredMap = firstTarget(action, 2)
    if not spellId then
        return ensureHandled()
    end
    if requiredMap and requiredMap ~= 0 and player:mapID() ~= requiredMap then
        return {}
    end
    player:setSpellLevel(spellId, 1, false)
    return {}
end)

registerHandler(11, function(self, npc, player, action)
    local alignment = firstTarget(action, 1)
    if not alignment then
        return ensureHandled()
    end
    local replace = firstTarget(action, 2)
    player:setFaction(alignment, replace and replace ~= 0)
    return {}
end)

local function handleDungeonTeleport(self, npc, player, action, removeKey)
    local mapId = firstTarget(action, 1)
    local cellId = firstTarget(action, 2)
    local itemId = firstTarget(action, 3)
    local requiredMap = firstTarget(action, 4)
    if not mapId or not cellId then
        return ensureHandled()
    end
    if requiredMap and requiredMap ~= 0 and player:mapID() ~= requiredMap then
        return {}
    end
    if itemId and itemId > 0 then
        if removeKey then
            if not player:consumeItem(itemId, 1) then
                return {}
            end
        else
            -- check possession by attempting to consume then refund if needed
            if not player:consumeItem(itemId, 1) then
                return {}
            end
            player:addItem(itemId, 1)
        end
    end
    player:teleport(mapId, cellId)
    return {closeDialog = true}
end

registerHandler(15, function(self, npc, player, action)
    return handleDungeonTeleport(self, npc, player, action, true)
end)

registerHandler(16, function(self, npc, player, action)
    return handleDungeonTeleport(self, npc, player, action, false)
end)

registerHandler(17, function(self, npc, player, action)
    local jobId = firstTarget(action, 1)
    local xp = firstTarget(action, 2)
    if not jobId or not xp then
        return ensureHandled()
    end
    player:addJobXP(jobId, xp)
    return {}
end)

registerHandler(18, function(self, npc, player, action)
    local mapId, cellId = player:savedPosition()
    if not mapId or mapId <= 0 or not cellId then
        return ensureHandled()
    end
    player:teleport(mapId, cellId)
    return { closeDialog = true }
end)

registerHandler(21, function(self, npc, player, action)
    local minValue = firstTarget(action, 1)
    if not minValue then
        return ensureHandled()
    end
    local maxValue = firstTarget(action, 2) or minValue
    if maxValue < minValue then
        maxValue = minValue
    end
    local delta = math_random(minValue, maxValue)
    if delta ~= 0 then
        player:modEnergy(delta)
    end
    return {}
end)

registerHandler(27, function(self, npc, player, action)
    local raw = action.rawArgs
    if not raw or raw == "" then
        return ensureHandled()
    end

    local mobSpec, requiredMap = raw:match("([^:]+):?(.*)")
    if requiredMap and requiredMap ~= "" then
        local mapId = tonumber(requiredMap)
        if mapId and mapId ~= 0 and player:mapID() ~= mapId then
            return ensureHandled()
        end
    end

    local mobDefs = {}
    for token in mobSpec:gmatch("[^|]+") do
        local monsterId, grade = token:match("(-?%d+),(-?%d+)")
        monsterId = tonumber(monsterId)
        grade = tonumber(grade)
        if monsterId and grade then
            table.insert(mobDefs, { monsterId, { grade } })
        end
    end

    if #mobDefs == 0 then
        return ensureHandled()
    end

    local cell = player:cell()
    player:forceFight({ cell, mobDefs })
    return { closeDialog = true }
end)

registerHandler(22, function(self, npc, player, action)
    local xp = firstTarget(action, 1)
    if not xp or xp <= 0 then
        return ensureHandled()
    end
    player:addXP(xp, true)
    return {}
end)

registerHandler(23, function(self, npc, player, action)
    local jobId = firstTarget(action, 1)
    if not jobId then
        return ensureHandled()
    end
    local requiredMap = firstTarget(action, 2)
    if requiredMap and requiredMap ~= 0 and player:mapID() ~= requiredMap then
        return {}
    end
    player:tryUnlearnJob(jobId)
    return {}
end)

registerHandler(40, function(self, npc, player, action)
    local questIds = parseQuestIds(action)
    if #questIds == 0 then
        return ensureHandled()
    end
    for _, questId in ipairs(questIds) do
        local quest = QUESTS[questId]
        if quest then
            quest:startFor(player, npc.id)
        end
    end
    return {}
end)

registerHandler(38, function(self, npc, player, action)
    local emoteId = firstTarget(action, 1) or toNumber(action.rawArgs)
    if not emoteId or emoteId <= 0 then
        return ensureHandled()
    end
    if player:hasEmote(emoteId) then
        return {}
    end
    player:learnEmote(emoteId)
    return {}
end)

registerHandler(105, function(self, npc, player, action)
    player:resetStats(true)
    return {}
end)

registerHandler(171, function(self, npc, player, action)
    local faction = firstTarget(action, 1) or toNumber(action.rawArgs)
    if not faction then
        return ensureHandled()
    end
    local replace = firstTarget(action, 2)
    player:setFaction(faction, replace and replace ~= 0)
    return {}
end)

registerHandler(53, function(self, npc, player, action)
    local mapId = firstTarget(action, 1)
    if not mapId then
        return ensureHandled()
    end
    player:compassTo(mapId)
    return {}
end)

local function cloneList(list)
    local out = {}
    if not list then
        return out
    end
    for i, value in ipairs(list) do
        out[i] = value
    end
    return out
end

---@param config table
---@return LegacyDialog
function LegacyDialog.new(config)
    local self = setmetatable({}, LegacyDialog)
    self.id = config.id
    self.startQuestions = cloneList(config.startQuestions)
    self.questions = config.questions or {}
    self.responseActions = config.responseActions or {}
    self._warnedResponses = {}
    return self
end

---@param player Player
---@param questionId number
function LegacyDialog:ask(player, questionId)
    local question = self.questions[questionId]
    if not question then
        if JLogF then
            JLogF("LegacyDialog: NPC #{} missing question #{}", self.id or -1, questionId)
        end
        player:endDialog()
        return
    end

    local responses = question.responses or {}
    if #responses > 0 then
        player:ask(questionId, responses)
    else
        player:ask(questionId)
    end
end

---@param responseId number
---@return number|nil, boolean, boolean, string[]
function LegacyDialog:handleResponse(npc, player, responseId)
    local actions = self.responseActions[responseId]
    if not actions or #actions == 0 then
        return nil, false, false, {}
    end

    local nextQuestion = nil
    local handled = false
    local closeDialog = false
    local unsupported = {}

    for _, action in ipairs(actions) do
        if action.type == 1 then
            local target = action.targets and action.targets[1]
            if target and target ~= 0 then
                nextQuestion = target
                handled = true
            end
        else
            local handler = ACTION_HANDLERS[action.type]
            if handler then
                local ok, result = pcall(handler, self, npc, player, action)
                if not ok then
                    if JLogF then
                        JLogF(
                            "LegacyDialog: NPC #{} response #{} failed to apply action type {}: {}",
                            self.id or -1,
                            responseId,
                            action.type,
                            tostring(result)
                        )
                    end
                else
                    handled = true
                    if result then
                        if result.nextQuestion and result.nextQuestion ~= 0 then
                            nextQuestion = result.nextQuestion
                        end
                        if result.closeDialog then
                            closeDialog = true
                        end
                    end
                end
            else
                table.insert(unsupported, string.format("type=%s", action.type))
            end
        end
    end

    return nextQuestion, handled, closeDialog, unsupported
end

---@param npc Npc
---@param player Player
---@param answer number
function LegacyDialog:onTalk(npc, player, answer)
    answer = answer or 0
    if answer == 0 then
        local startQuestion = self.startQuestions[1]
        if startQuestion then
            self:ask(player, startQuestion)
        else
            player:endDialog()
        end
        return
    end

    local nextQuestion, handled, closeDialog, unsupported = self:handleResponse(npc, player, answer)
    if nextQuestion then
        self:ask(player, nextQuestion)
        return
    end

    if #unsupported > 0 and not self._warnedResponses[answer] then
        self._warnedResponses[answer] = true
        if JLogF then
            JLogF("LegacyDialog: NPC #{} response #{} has unsupported legacy actions ({}).", self.id or -1, answer, table.concat(unsupported, ", "))
        end
    end

    if closeDialog or handled then
        player:endDialog()
        return
    end

    player:endDialog()
end

return setmetatable(LegacyDialog, {
    __call = function(_, config)
        return LegacyDialog.new(config)
    end,
})
