local npc = Npc(176, 9067)

local MAGUS_OPTIONS = {2909, 2910, 2911, 2912, 2914, 2915, 2916, 2918, 2919, 2920, 2921, 2922}
local MAGUS_JOBS = {
    [2909] = ShoemagusJob,
    [2910] = CostumagusJob,
    [2911] = JewelmagusJob,
    [2912] = BowCarvmagusJob,
    [2913] = AxeSmithmagusJob,
    [2914] = BowCarvmagusJob,
    [2915] = DaggerSmithmagusJob,
    [2916] = HammerSmithmagusJob,
    [2918] = ShovelSmithmagusJob,
    [2919] = StaffCarvmagusJob,
    [2920] = SwordSmithmagusJob,
    [2921] = WandCarvmagusJob
}

npc.sales = {
    {item=1567},
    {item=1572},
    {item=1634},
    {item=7494}
}

---@param p Player
---@param answer number
function npc:onTalk(p, answer)
    if answer == 0 then p:ask(664, {573, 572, 571, 574})
    elseif answer == 571 then p:ask(665)
    elseif answer == 572 then p:ask(666, MAGUS_OPTIONS)
    elseif answer == 2922 then p:endDialog()
    elseif MAGUS_JOBS[answer] then
        if p:mapID() == 2198 and p:tryLearnJob(MAGUS_JOBS[answer]) then
            p:ask(666, MAGUS_OPTIONS)
        else
            p:ask(668)
        end
    elseif answer == 573 then p:ask(667, {575, 576})
    elseif answer == 576 then p:ask(670)
    elseif answer == 575 then p:ask(669)
    elseif answer == 574 then p:ask(668)
    end
end

RegisterNPCDef(npc)
