package neoforge_carpet.script.exception;

import neoforge_carpet.script.value.Value;

import javax.annotation.Nullable;

public class ContinueStatement extends ExitStatement
{
    public ContinueStatement(@Nullable Value value)
    {
        super(value);
    }
}
