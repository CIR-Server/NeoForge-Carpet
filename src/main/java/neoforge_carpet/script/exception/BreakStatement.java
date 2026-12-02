package neoforge_carpet.script.exception;

import neoforge_carpet.script.value.Value;

import javax.annotation.Nullable;

public class BreakStatement extends ExitStatement
{
    public BreakStatement(@Nullable Value value)
    {
        super(value);
    }
}
